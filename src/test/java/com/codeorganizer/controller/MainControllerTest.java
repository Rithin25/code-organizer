package com.codeorganizer.controller;

import com.codeorganizer.config.TestConfig;
import com.codeorganizer.service.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oauth2Login;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.mockito.Mockito.*;

@WebMvcTest(MainController.class)
@Import(TestConfig.class)
class MainControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private UserService userService;

    @Test
    void index_ReturnsIndexView() throws Exception {
        mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(view().name("index"));
    }

    @Test
    void loginPage_NoError_ReturnsLoginView() throws Exception {
        mockMvc.perform(get("/login"))
                .andExpect(status().isOk())
                .andExpect(view().name("login"));
    }

    @Test
    void loginPage_WithNotRegisteredError_ShowsErrorMessage() throws Exception {
        mockMvc.perform(get("/login")
                        .param("error", "not_registered"))
                .andExpect(status().isOk())
                .andExpect(view().name("login"))
                .andExpect(model().attribute("errorMsg", "Google authentication failed. Please try again."));
    }

    @Test
    void registerPage_Unauthenticated_StartsGoogleLogin() throws Exception {
        mockMvc.perform(get("/register"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/oauth2/authorization/google"));
    }

    @Test
    void registerPage_NewOAuthUser_ReturnsRegistrationForm() throws Exception {
        when(userService.isEmailRegistered("test@example.com")).thenReturn(false);

        mockMvc.perform(get("/register").with(oauth2Login()
                        .attributes(attributes -> attributes.put("email", "test@example.com"))))
                .andExpect(status().isOk())
                .andExpect(view().name("register"))
                .andExpect(model().attribute("email", "test@example.com"));
    }

    @Test
    void completeRegistration_CreatesUserFromAuthenticatedEmail() throws Exception {
        when(userService.isEmailRegistered("test@example.com")).thenReturn(false);

        mockMvc.perform(post("/register")
                        .with(oauth2Login().attributes(attributes -> attributes.put("email", "test@example.com")))
                        .with(csrf())
                        .param("username", "newuser"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/home"));

        verify(userService).createUser("test@example.com", "newuser");
    }

    @Test
    void completeRegistration_InvalidUsername_ShowsValidationError() throws Exception {
        when(userService.isEmailRegistered("test@example.com")).thenReturn(false);

        mockMvc.perform(post("/register")
                        .with(oauth2Login().attributes(attributes -> attributes.put("email", "test@example.com")))
                        .with(csrf())
                        .param("username", "ab!"))
                .andExpect(status().isOk())
                .andExpect(view().name("register"))
                .andExpect(model().attributeHasFieldErrors("registration", "username"));

        verify(userService, never()).createUser(anyString(), anyString());
    }

    @Test
    void home_ForwardsToQuestions() throws Exception {
        mockMvc.perform(get("/home"))
                .andExpect(status().isOk())
                .andExpect(forwardedUrl("/questions"));
    }

    @Test
    void dashboard_RedirectsToQuestions() throws Exception {
        mockMvc.perform(get("/dashboard"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/questions"));
    }
}
