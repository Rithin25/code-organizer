package com.codeorganizer.controller;

import com.codeorganizer.service.UserService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class UsernameController {

    private final UserService userService;

    @Autowired
    public UsernameController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping("/check-username")
    public ResponseEntity<Map<String, Object>> checkUsernameAvailability(
            @RequestParam("username") String username) {

        Map<String, Object> response = new HashMap<>();
        System.out.println("Checking username availability for: " + username);

        // Validate username format
        if (username == null || username.trim().length() < 3 || username.length() > 20) {
            response.put("available", false);
            response.put("message", "Username must be 3-20 characters long");
            return ResponseEntity.badRequest().body(response);
        }

        if (!username.matches("^[a-zA-Z0-9_]+$")) {
            response.put("available", false);
            response.put("message", "Username can only contain letters, numbers, and underscores");
            return ResponseEntity.badRequest().body(response);
        }

        // Check if username exists (case-insensitive) using service
        boolean available = userService.isUsernameAvailable(username);
        System.out.println("Username " + username + " available: " + available);

        response.put("available", available);
        response.put("message", available ? "Username is available" : "Username is already taken");
        return ResponseEntity.ok(response);
    }

    @PostMapping("/set-pending-username")
    public ResponseEntity<Map<String, Object>> setPendingUsername(
            @RequestParam("username") String username,
            HttpServletRequest request) {

        Map<String, Object> response = new HashMap<>();
        System.out.println("Setting pending username: " + username);
        System.out.println("Session ID: " + request.getSession().getId());

        // Validate username before storing
        if (username == null || username.trim().length() < 3 || username.length() > 20) {
            response.put("success", false);
            response.put("message", "Invalid username length");
            return ResponseEntity.badRequest().body(response);
        }

        if (!username.matches("^[a-zA-Z0-9_]+$")) {
            response.put("success", false);
            response.put("message", "Invalid username format");
            return ResponseEntity.badRequest().body(response);
        }

        // Double-check availability with locking to prevent race conditions
        synchronized(this) {
            if (!userService.isUsernameAvailable(username)) {
                System.out.println("Username " + username + " is no longer available");
                response.put("success", false);
                response.put("message", "Username no longer available");
                return ResponseEntity.badRequest().body(response);
            }

            // Store in session with extended attributes
            request.getSession().setAttribute("pendingUsername", username);
            request.getSession().setAttribute("pendingUsernameTimestamp", System.currentTimeMillis());
            request.getSession().setMaxInactiveInterval(600); // 10 minutes
            System.out.println("Username stored in session successfully");
        }

        response.put("success", true);
        response.put("message", "Username stored successfully");
        return ResponseEntity.ok(response);
    }
}
