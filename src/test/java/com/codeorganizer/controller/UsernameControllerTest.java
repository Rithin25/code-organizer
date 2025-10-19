package com.codeorganizer.controller;

import com.codeorganizer.config.TestConfig;
import com.codeorganizer.service.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(UsernameController.class)
@Import(TestConfig.class)
class UsernameControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private UserService userService;

    @Test
    void checkUsernameAvailability_Available() throws Exception {
        when(userService.isUsernameAvailable("testuser")).thenReturn(true);

        mockMvc.perform(get("/api/check-username")
                        .param("username", "testuser"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(true))
                .andExpect(jsonPath("$.message").value("Username is available"));
    }

    @Test
    void checkUsernameAvailability_NotAvailable() throws Exception {
        when(userService.isUsernameAvailable("existinguser")).thenReturn(false);

        mockMvc.perform(get("/api/check-username")
                        .param("username", "existinguser"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(false))
                .andExpect(jsonPath("$.message").value("Username is already taken"));
    }

    @Test
    void checkUsernameAvailability_InvalidUsername() throws Exception {
        mockMvc.perform(get("/api/check-username")
                        .param("username", "ab"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.available").value(false))
                .andExpect(jsonPath("$.message").value("Username must be 3-20 characters long"));
    }

    @Test
    void setPendingUsername_Success() throws Exception {
        when(userService.isUsernameAvailable("validuser")).thenReturn(true);

        mockMvc.perform(post("/api/set-pending-username")
                        .param("username", "validuser")
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value("Username stored successfully"));
    }
}
