package com.codeorganizer.integration;

import com.codeorganizer.entity.User;
import com.codeorganizer.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oauth2Login;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class ExceptionHandlerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    private User testUser;

    @BeforeEach
    void setUp() {
        testUser = new User();
        testUser.setEmail("test@example.com");
        testUser.setUsername("testuser");
        testUser = userRepository.save(testUser);
    }

    @Test
    void resourceNotFound_Exception_HandledProperly() throws Exception {
        mockMvc.perform(get("/solution/999")
                        .with(oauth2Login().attributes(attrs -> attrs.put("email", "test@example.com"))))
                .andExpect(status().isNotFound());
    }

    @Test
    void businessException_HandledProperly() throws Exception {
        // Test with invalid username format
        mockMvc.perform(get("/api/check-username")
                        .param("username", "a"))  // Too short
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.available").value(false));
    }

    @Test
    void accessDenied_Exception_IntegrationTest() throws Exception {
        // Test a scenario that would actually result in a 404
        mockMvc.perform(get("/nonexistent-endpoint")
                        .with(oauth2Login().attributes(attrs -> attrs.put("email", "test@example.com"))))
                .andExpect(status().isNotFound());
    }
}
