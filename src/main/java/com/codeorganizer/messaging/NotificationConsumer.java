package com.codeorganizer.messaging;

import com.codeorganizer.exception.BusinessException;
import com.codeorganizer.service.NotificationService;
import com.codeorganizer.observability.ApplicationMetrics;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;

@Component
@ConditionalOnProperty(name = "app.kafka.enabled", havingValue = "true", matchIfMissing = true)
public class NotificationConsumer {

    private static final Logger log = LoggerFactory.getLogger(NotificationConsumer.class);

    private final ObjectMapper objectMapper;
    private final NotificationService notificationService;
    private final ApplicationMetrics metrics;

    public NotificationConsumer(ObjectMapper objectMapper,
                                NotificationService notificationService,
                                ApplicationMetrics metrics) {
        this.objectMapper = objectMapper;
        this.notificationService = notificationService;
        this.metrics = metrics;
    }

    @KafkaListener(topics = "${app.kafka.activity-topic:user-activity-events.v1}")
    public void consume(String payload) {
        try {
            UserActivityEvent event = objectMapper.readValue(payload, UserActivityEvent.class);
            putIfPresent("correlationId", event.correlationId());
            putIfPresent("eventId", event.eventId());
            try {
                notificationService.createNotificationIfAbsent(event);
                metrics.notificationConsumed();
                log.info("activity event projected to notification eventType={} targetUserId={}",
                        event.eventType(), event.targetUserId());
            } finally {
                MDC.remove("eventId");
                MDC.remove("correlationId");
            }
        } catch (JsonProcessingException ex) {
            metrics.notificationConsumptionFailed();
            log.error("invalid user activity event payload errorType={}", ex.getClass().getSimpleName());
            throw new BusinessException("Invalid user activity event payload", ex);
        } catch (RuntimeException ex) {
            metrics.notificationConsumptionFailed();
            log.error("activity event notification projection failed errorType={}",
                    ex.getClass().getSimpleName(), ex);
            throw ex;
        }
    }

    private void putIfPresent(String key, String value) {
        if (value != null && !value.isBlank()) {
            MDC.put(key, value);
        }
    }
}
