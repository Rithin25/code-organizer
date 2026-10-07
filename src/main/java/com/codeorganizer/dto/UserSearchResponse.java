package com.codeorganizer.dto;

public record UserSearchResponse(
        Long id,
        String username,
        String displayName,
        String avatarUrl
) {}
