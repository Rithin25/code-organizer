package com.codeorganizer.integration;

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
class SecurityIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void accessPublicEndpoints_NoAuthentication_Success() throws Exception {
        // Test GET endpoint that should be public
        mockMvc.perform(get("/api/check-username")
                        .param("username", "testuser"))
                .andExpect(status().isOk());

    }

    @Test
    void authenticatedPostWithoutCsrf_IsForbidden() throws Exception {
        mockMvc.perform(post("/register")
                        .with(oauth2Login().attributes(attributes ->
                                attributes.put("email", "test@example.com")))
                        .param("username", "testuser"))
                .andExpect(status().isForbidden());
    }

    @Test
    void accessProtectedEndpoints_NoAuthentication_RedirectsToLogin() throws Exception {
        mockMvc.perform(get("/questions"))
                .andExpect(status().is3xxRedirection());

        mockMvc.perform(get("/profile"))
                .andExpect(status().is3xxRedirection());
    }
}
