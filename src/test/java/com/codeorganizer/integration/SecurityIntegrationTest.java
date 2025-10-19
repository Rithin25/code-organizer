package com.codeorganizer.integration;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class SecurityIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void accessPublicEndpoints_NoAuthentication_Success() throws Exception {
        // Test GET endpoint that should be public
        mockMvc.perform(get("/api/check-username")
                        .param("username", "testuser"))
                .andExpect(status().isOk());

        // Test POST endpoint that should be public (with CSRF token)
        mockMvc.perform(post("/api/set-pending-username")
                        .param("username", "testuser")
                        .with(csrf()))
                .andExpect(status().isOk());
    }

    @Test
    void accessProtectedEndpoints_NoAuthentication_RedirectsToLogin() throws Exception {
        mockMvc.perform(get("/questions"))
                .andExpect(status().is3xxRedirection());

        mockMvc.perform(get("/profile"))
                .andExpect(status().is3xxRedirection());
    }
}
