package com.codeorganizer.observability;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.stereotype.Component;

@Component
public class ApplicationMetrics {

    private final Counter outboxCreated;
    private final Counter outboxPublished;
    private final Counter outboxFailed;
    private final Counter notificationsConsumed;
    private final Counter notificationConsumptionFailed;

    public ApplicationMetrics(MeterRegistry registry) {
        outboxCreated = counter(registry, "codeorganizer.outbox.events", "created");
        outboxPublished = counter(registry, "codeorganizer.outbox.events", "published");
        outboxFailed = counter(registry, "codeorganizer.outbox.events", "failed");
        notificationsConsumed = counter(registry, "codeorganizer.kafka.notification.events", "consumed");
        notificationConsumptionFailed = counter(registry, "codeorganizer.kafka.notification.events", "failed");
    }

    public void outboxCreated() {
        outboxCreated.increment();
    }

    public void outboxPublished() {
        outboxPublished.increment();
    }

    public void outboxFailed() {
        outboxFailed.increment();
    }

    public void notificationConsumed() {
        notificationsConsumed.increment();
    }

    public void notificationConsumptionFailed() {
        notificationConsumptionFailed.increment();
    }

    private Counter counter(MeterRegistry registry, String name, String outcome) {
        return Counter.builder(name)
                .description("Code Organizer asynchronous event outcomes")
                .tag("outcome", outcome)
                .register(registry);
    }
}
