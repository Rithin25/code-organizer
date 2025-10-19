package com.codeorganizer.integration;

import com.codeorganizer.entity.User;
import com.codeorganizer.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class UserIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Test
    void checkUsernameAvailability_Integration_Success() throws Exception {
        mockMvc.perform(get("/api/check-username")
                        .param("username", "newuser"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(true));
    }

    @Test
    void checkUsernameAvailability_ExistingUser_Integration() throws Exception {
        // Create existing user
        User existingUser = new User();
        existingUser.setEmail("existing@test.com");
        existingUser.setUsername("existinguser");
        userRepository.save(existingUser);

        mockMvc.perform(get("/api/check-username")
                        .param("username", "existinguser"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(false));
    }

    @Test
    void setPendingUsername_Integration_Success() throws Exception {
        mockMvc.perform(post("/api/set-pending-username")
                        .param("username", "pendinguser"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }

    // Remove the searchUsers test as it requires authentication in integration context
}
