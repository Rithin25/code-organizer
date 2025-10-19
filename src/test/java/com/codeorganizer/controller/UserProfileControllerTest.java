package com.codeorganizer.controller;

import com.codeorganizer.entity.Question;
import com.codeorganizer.entity.User;
import com.codeorganizer.service.QuestionService;
import com.codeorganizer.service.UserService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oauth2Login;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(UserProfileController.class)
class UserProfileControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private UserService userService;

    @MockitoBean
    private QuestionService questionService;

    private User currentUser;
    private User profileUser;
    private List<Question> questions;

    @BeforeEach
    void setUp() {
        currentUser = new User();
        currentUser.setId(1L);
        currentUser.setEmail("test@example.com");
        currentUser.setUsername("testuser");

        profileUser = new User();
        profileUser.setId(2L);
        profileUser.setEmail("profile@example.com");
        profileUser.setUsername("profileuser");

        Question q1 = new Question();
        q1.setId(1L);
        q1.setTitle("Test Question 1");
        q1.setDifficulty(2);
        q1.setTopics(Arrays.asList("Array", "String"));
        q1.setPublic(true);

        questions = Arrays.asList(q1);
    }

    @Test
    void viewUserProfile_Success() throws Exception {
        when(userService.getUserByEmailOrThrow("test@example.com")).thenReturn(currentUser);
        when(userService.getUserByUsernameOrThrow("profileuser")).thenReturn(profileUser);
        when(questionService.getPublicQuestionsByUser(profileUser)).thenReturn(questions);

        mockMvc.perform(get("/users/profileuser")
                        .with(oauth2Login().attributes(attrs -> attrs.put("email", "test@example.com"))))
                .andExpect(status().isOk())
                .andExpect(view().name("user-profile"))
                .andExpect(model().attributeExists("profileUser"))
                .andExpect(model().attributeExists("currentUser"))
                .andExpect(model().attributeExists("publicQuestions"));
    }

    @Test
    void viewUserProfile_WithFilters() throws Exception {
        when(userService.getUserByEmailOrThrow("test@example.com")).thenReturn(currentUser);
        when(userService.getUserByUsernameOrThrow("profileuser")).thenReturn(profileUser);
        when(questionService.getPublicQuestionsByUser(profileUser)).thenReturn(questions);

        mockMvc.perform(get("/users/profileuser")
                        .param("search", "test")
                        .param("difficulty", "2")
                        .param("topics", "Array")
                        .with(oauth2Login().attributes(attrs -> attrs.put("email", "test@example.com"))))
                .andExpect(status().isOk())
                .andExpect(model().attribute("currentSearch", "test"))
                .andExpect(model().attribute("currentDifficulty", 2));
    }
}
