package com.codeorganizer.controller;

import com.codeorganizer.config.TestConfig;
import com.codeorganizer.dto.UserSearchResponse;
import com.codeorganizer.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Arrays;
import java.util.Collections;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(UserSearchController.class)
@Import(TestConfig.class)
class UserSearchControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private UserService userService;

    private com.codeorganizer.entity.User user1, user2;

    @BeforeEach
    void setUp() {
        user1 = new com.codeorganizer.entity.User();
        user1.setId(1L);
        user1.setUsername("testuser1");
        user1.setEmail("test1@example.com");

        user2 = new com.codeorganizer.entity.User();
        user2.setId(2L);
        user2.setUsername("testuser2");
        user2.setEmail("test2@example.com");
    }

    @Test
    void searchUsers_Success() throws Exception {
        when(userService.searchUserResponses(eq("test"), any(PageRequest.class)))
                .thenReturn(Arrays.asList(
                        new UserSearchResponse(1L, "testuser1", "testuser1", null),
                        new UserSearchResponse(2L, "testuser2", "testuser2", null)));

        mockMvc.perform(get("/api/search/users")
                        .param("q", "test")
                        .param("limit", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].username").value("testuser1"))
                .andExpect(jsonPath("$[1].username").value("testuser2"));
    }

    @Test
    void searchUsers_NoResults() throws Exception {
        when(userService.searchUserResponses(eq("nonexistent"), any(PageRequest.class)))
                .thenReturn(Collections.emptyList());

        mockMvc.perform(get("/api/search/users")
                        .param("q", "nonexistent")
                        .param("limit", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void searchUsers_DefaultLimit() throws Exception {
        when(userService.searchUserResponses(eq("test"), any(PageRequest.class)))
                .thenReturn(Arrays.asList(
                        new UserSearchResponse(1L, "testuser1", "testuser1", null)));

        mockMvc.perform(get("/api/search/users")
                        .param("q", "test"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void searchUsers_UsesRequestedPage() throws Exception {
        when(userService.searchUserResponses(eq("test"), eq(PageRequest.of(2, 5))))
                .thenReturn(Collections.singletonList(
                        new UserSearchResponse(3L, "testuser3", "testuser3", null)));

        mockMvc.perform(get("/api/search/users")
                        .param("q", "test")
                        .param("page", "2")
                        .param("limit", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].username").value("testuser3"));

        verify(userService).searchUserResponses("test", PageRequest.of(2, 5));
    }
}
