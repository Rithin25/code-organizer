package com.codeorganizer.controller;

import com.codeorganizer.config.TestConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(MainController.class)
@Import(TestConfig.class)
class MainControllerTest {

    @Autowired
    private MockMvc mockMvc;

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
                .andExpect(model().attribute("errorMsg", "This Google account is not registered. Please sign up."));
    }

    @Test
    void registerPage_NoError_ReturnsRegisterView() throws Exception {
        mockMvc.perform(get("/register"))
                .andExpect(status().isOk())
                .andExpect(view().name("register"));
    }

    @Test
    void registerPage_WithAlreadyRegisteredError_ShowsErrorMessage() throws Exception {
        mockMvc.perform(get("/register")
                        .param("error", "already_registered"))
                .andExpect(status().isOk())
                .andExpect(view().name("register"))
                .andExpect(model().attribute("errorMsg", "This Google account is already registered."));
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
