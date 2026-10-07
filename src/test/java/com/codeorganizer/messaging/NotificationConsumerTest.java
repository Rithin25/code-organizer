package com.codeorganizer.messaging;

import com.codeorganizer.service.NotificationService;
import com.codeorganizer.observability.ApplicationMetrics;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class NotificationConsumerTest {

    @Test
    void consume_DeserializesAndCreatesNotificationIdempotently() throws Exception {
        ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();
        NotificationService notificationService = mock(NotificationService.class);
        NotificationConsumer consumer = new NotificationConsumer(
                objectMapper, notificationService, new ApplicationMetrics(new SimpleMeterRegistry()));
        UserActivityEvent event = new UserActivityEvent(
                1, "event-1", ActivityEventType.COMMENT_REPLIED, 2L, 1L,
                10L, 20L, 30L, 25L, "Two Sum",
                LocalDateTime.of(2026, 10, 4, 12, 0), null);

        consumer.consume(objectMapper.writeValueAsString(event));

        verify(notificationService).createNotificationIfAbsent(event);
    }
}
