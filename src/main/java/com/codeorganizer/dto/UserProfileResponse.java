package com.codeorganizer.dto;

import com.codeorganizer.entity.User;

import java.io.Serializable;
import java.time.LocalDate;

public record UserProfileResponse(
        Long id,
        String email,
        String username,
        Long version,
        String profilePictureUrl,
        LocalDate dob,
        String phone
) implements Serializable {

    public static UserProfileResponse from(User user) {
        return new UserProfileResponse(
                user.getId(),
                user.getEmail(),
                user.getUsername(),
                user.getVersion(),
                user.getProfilePictureUrl(),
                user.getDob(),
                user.getPhone());
    }
}
