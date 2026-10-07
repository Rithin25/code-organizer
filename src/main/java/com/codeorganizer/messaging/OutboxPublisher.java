package com.codeorganizer.messaging;

import com.codeorganizer.service.OutboxClaimService;
import com.codeorganizer.observability.ApplicationMetrics;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.concurrent.TimeUnit;
import java.util.UUID;

@Component
@ConditionalOnProperty(name = {"app.kafka.enabled", "app.outbox.publisher.enabled"},
        havingValue = "true", matchIfMissing = true)
public class OutboxPublisher {

    private static final int MAX_ERROR_LENGTH = 1000;
    private static final Logger log = LoggerFactory.getLogger(OutboxPublisher.class);

    private final OutboxClaimService outboxClaimService;
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final String topic;
    private final int batchSize;
    private final Duration sendTimeout;
    private final Duration claimTimeout;
    private final ApplicationMetrics metrics;
    private final String workerId = UUID.randomUUID().toString();

    public OutboxPublisher(OutboxClaimService outboxClaimService,
                           KafkaTemplate<String, String> kafkaTemplate,
                           @Value("${app.kafka.activity-topic:user-activity-events.v1}") String topic,
                           @Value("${app.outbox.publisher.batch-size:50}") int batchSize,
                           @Value("${app.outbox.publisher.send-timeout:10s}") Duration sendTimeout,
                           @Value("${app.outbox.publisher.claim-timeout:1m}") Duration claimTimeout,
                           ApplicationMetrics metrics) {
        this.outboxClaimService = outboxClaimService;
        this.kafkaTemplate = kafkaTemplate;
        this.topic = topic;
        this.batchSize = batchSize;
        this.sendTimeout = sendTimeout;
        this.claimTimeout = claimTimeout;
        this.metrics = metrics;
    }

    @Scheduled(fixedDelayString = "${app.outbox.publisher.fixed-delay:2s}")
    public void publishPending() {
        for (ClaimedOutboxEvent event : outboxClaimService.claimBatch(workerId, batchSize, claimTimeout)) {
            try (MDC.MDCCloseable ignored = MDC.putCloseable("eventId", event.id())) {
                kafkaTemplate.send(topic, event.aggregateId(), event.payload())
                        .get(sendTimeout.toMillis(), TimeUnit.MILLISECONDS);
                outboxClaimService.markPublished(event.id(), workerId);
                metrics.outboxPublished();
                log.info("outbox event published topic={} aggregateId={}", topic, event.aggregateId());
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                recordFailure(event, ex);
                break;
            } catch (Exception ex) {
                recordFailure(event, ex);
            }
        }
    }

    private void recordFailure(ClaimedOutboxEvent event, Exception exception) {
        try (MDC.MDCCloseable ignored = MDC.putCloseable("eventId", event.id())) {
            int attempts = event.attempts() + 1;
            long retryDelaySeconds = Math.min(300L, 1L << Math.min(attempts, 8));
            String message = exception.getMessage() == null
                    ? exception.getClass().getSimpleName()
                    : exception.getMessage();

            outboxClaimService.markFailed(
                    event,
                    workerId,
                    LocalDateTime.now().plusSeconds(retryDelaySeconds),
                    message.substring(0, Math.min(message.length(), MAX_ERROR_LENGTH)));
            metrics.outboxFailed();
            log.error("outbox event publication failed attempts={} retryDelaySeconds={} errorType={}",
                    attempts, retryDelaySeconds, exception.getClass().getSimpleName(), exception);
        }
    }
}
