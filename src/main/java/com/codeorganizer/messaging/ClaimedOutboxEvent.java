package com.codeorganizer.messaging;

public record ClaimedOutboxEvent(
        String id,
        String aggregateId,
        String payload,
        int attempts
) {
}
