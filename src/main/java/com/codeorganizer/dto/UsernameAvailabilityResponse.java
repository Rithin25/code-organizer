package com.codeorganizer.dto;

public record UsernameAvailabilityResponse(
        boolean available,
        String message
) {}
