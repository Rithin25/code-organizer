package com.codeorganizer.controller;

import com.codeorganizer.service.UserService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import com.codeorganizer.dto.UsernameAvailabilityResponse;

@RestController
@RequestMapping("/api")
public class UsernameController {

    private final UserService userService;

    public UsernameController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping("/check-username")
    public ResponseEntity<UsernameAvailabilityResponse> checkUsernameAvailability(
            @RequestParam("username") String username) {

        // Validate username format
        if (username == null || username.trim().length() < 3 || username.length() > 20) {
            return ResponseEntity.badRequest().body(new UsernameAvailabilityResponse(
                    false, "Username must be 3-20 characters long"));
        }

        if (!username.matches("^[a-zA-Z0-9_]+$")) {
            return ResponseEntity.badRequest().body(new UsernameAvailabilityResponse(
                    false, "Username can only contain letters, numbers, and underscores"));
        }

        // Check if username exists (case-insensitive) using service
        boolean available = userService.isUsernameAvailable(username);
        return ResponseEntity.ok(new UsernameAvailabilityResponse(available,
                available ? "Username is available" : "Username is already taken"));
    }

}
