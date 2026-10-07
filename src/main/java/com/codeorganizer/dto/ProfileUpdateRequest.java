package com.codeorganizer.dto;

import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;

@Data
public class ProfileUpdateRequest {

    @Past(message = "Date of birth must be in the past")
    private LocalDate dob;

    @Pattern(regexp = "^$|^[0-9+() -]{7,20}$", message = "Phone number format is invalid")
    private String phone;

    private MultipartFile profilePic;

    @NotNull(message = "Profile version is required")
    private Long version;
}
