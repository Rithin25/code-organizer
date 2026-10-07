package com.codeorganizer.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.util.List;

public record MarkNotificationsReadRequest(
        @NotEmpty(message = "notificationIds must not be empty")
        @Size(max = 100, message = "notificationIds must contain at most 100 values")
        List<@NotNull @Positive Long> notificationIds
) {
}
