package com.codeorganizer.dto;

import com.codeorganizer.entity.NotificationType;

import java.time.OffsetDateTime;

public record NotificationResponse(
        Long id,
        NotificationType type,
        String message,
        String targetUrl,
        boolean read,
        OffsetDateTime createdAt,
        OffsetDateTime readAt,
        Long actorId,
        String actorUsername
) {
}
