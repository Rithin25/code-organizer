package com.codeorganizer.config;

import com.codeorganizer.entity.OutboxStatus;
import com.codeorganizer.repository.OutboxEventRepository;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OutboxMetricsConfig {

    public OutboxMetricsConfig(MeterRegistry registry, OutboxEventRepository repository) {
        registerGauge(registry, repository, OutboxStatus.PENDING);
        registerGauge(registry, repository, OutboxStatus.PROCESSING);
    }

    private void registerGauge(MeterRegistry registry,
                               OutboxEventRepository repository,
                               OutboxStatus status) {
        Gauge.builder("codeorganizer.outbox.events.current", repository,
                        source -> source.countByStatus(status))
                .description("Current number of outbox events by status")
                .tag("status", status.name().toLowerCase())
                .register(registry);
    }
}
