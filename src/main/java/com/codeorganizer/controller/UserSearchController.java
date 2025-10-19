package com.codeorganizer.controller;

import com.codeorganizer.entity.User;
import com.codeorganizer.service.UserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api")
public class UserSearchController {

    private final UserService userService;

    @Autowired
    public UserSearchController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping("/search/users")
    public List<UserSearchResult> searchUsers(
            @RequestParam("q") String query,
            @RequestParam(defaultValue = "10") int limit) {

        Pageable pageable = PageRequest.of(0, limit);
        List<User> users = userService.searchUsers(query, pageable);

        return users.stream()
                .map(user -> new UserSearchResult(
                        user.getId(),
                        user.getUsername(),
                        user.getUsername(), // Use username as display name
                        user.getProfilePictureUrl()
                ))
                .collect(Collectors.toList());
    }

    // DTO for search results
    public static class UserSearchResult {
        public Long id;
        public String username;
        public String displayName;
        public String avatarUrl;

        public UserSearchResult(Long id, String username, String displayName, String avatarUrl) {
            this.id = id;
            this.username = username;
            this.displayName = displayName;
            this.avatarUrl = avatarUrl;
        }

        // Getters
        public Long getId() { return id; }
        public String getUsername() { return username; }
        public String getDisplayName() { return displayName; }
        public String getAvatarUrl() { return avatarUrl; }
    }
}
