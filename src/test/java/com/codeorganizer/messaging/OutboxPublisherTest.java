package com.codeorganizer.messaging;

import com.codeorganizer.service.OutboxClaimService;
import com.codeorganizer.observability.ApplicationMetrics;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.CompletableFuture;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@SuppressWarnings({"unchecked", "rawtypes"})
class OutboxPublisherTest {

    @Test
    void publishPending_MarksEventPublishedAfterKafkaAcknowledgement() {
        OutboxClaimService claimService = mock(OutboxClaimService.class);
        KafkaTemplate<String, String> kafkaTemplate = mock(KafkaTemplate.class);
        ClaimedOutboxEvent event = event();
        when(claimService.claimBatch(anyString(), eq(50), eq(Duration.ofMinutes(1))))
                .thenReturn(List.of(event));
        when(kafkaTemplate.send("user-activity-events.v1", "1", event.payload()))
                .thenReturn(CompletableFuture.completedFuture(mock(SendResult.class)));
        OutboxPublisher publisher = new OutboxPublisher(
                claimService, kafkaTemplate, "user-activity-events.v1", 50,
                Duration.ofSeconds(1), Duration.ofMinutes(1), metrics());

        publisher.publishPending();

        verify(claimService).markPublished(eq("event-1"), anyString());
    }

    @Test
    void publishPending_KafkaFailureLeavesEventPendingWithBackoff() {
        OutboxClaimService claimService = mock(OutboxClaimService.class);
        KafkaTemplate<String, String> kafkaTemplate = mock(KafkaTemplate.class);
        ClaimedOutboxEvent event = event();
        when(claimService.claimBatch(anyString(), eq(50), eq(Duration.ofMinutes(1))))
                .thenReturn(List.of(event));
        CompletableFuture<SendResult<String, String>> failure = new CompletableFuture<>();
        failure.completeExceptionally(new IllegalStateException("broker unavailable"));
        when(kafkaTemplate.send("user-activity-events.v1", "1", event.payload())).thenReturn(failure);
        OutboxPublisher publisher = new OutboxPublisher(
                claimService, kafkaTemplate, "user-activity-events.v1", 50,
                Duration.ofSeconds(1), Duration.ofMinutes(1), metrics());

        publisher.publishPending();

        verify(claimService).markFailed(
                eq(event), anyString(), any(java.time.LocalDateTime.class),
                org.mockito.ArgumentMatchers.contains("broker unavailable"));
    }

    private ClaimedOutboxEvent event() {
        return new ClaimedOutboxEvent("event-1", "1", "{}", 0);
    }

    private ApplicationMetrics metrics() {
        return new ApplicationMetrics(new SimpleMeterRegistry());
    }
}
