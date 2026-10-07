package com.codeorganizer.messaging;

import java.time.LocalDateTime;

/**
 * Stable Kafka contract describing user activity. Consumers decide how to
 * project the activity into notifications, analytics, audit records, or other
 * downstream views.
 */
public record UserActivityEvent(
        int schemaVersion,
        String eventId,
        ActivityEventType eventType,
        Long actorId,
        Long targetUserId,
        Long questionId,
        Long solutionId,
        Long commentId,
        Long parentCommentId,
        String questionTitle,
        LocalDateTime occurredAt,
        String correlationId
) {
    public static final int CURRENT_SCHEMA_VERSION = 1;
}
