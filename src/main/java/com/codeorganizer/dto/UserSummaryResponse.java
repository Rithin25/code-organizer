package com.codeorganizer.dto;

import com.codeorganizer.entity.User;

public record UserSummaryResponse(
        Long id,
        String username,
        String profilePictureUrl
) {
    public static UserSummaryResponse from(User user) {
        return new UserSummaryResponse(user.getId(), user.getUsername(), user.getProfilePictureUrl());
    }
}
