package com.codeorganizer.controller;

import com.codeorganizer.dto.UserSearchResponse;
import com.codeorganizer.service.UserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
public class UserSearchController {

    private final UserService userService;

    @Autowired
    public UserSearchController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping("/search/users")
    public List<UserSearchResponse> searchUsers(
            @RequestParam("q") String query,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int limit) {

        Pageable pageable = PageRequest.of(page, limit);
        return userService.searchUserResponses(query, pageable);
    }

}
