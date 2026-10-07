package com.codeorganizer.controller;

import com.codeorganizer.dto.QuestionResponse;
import com.codeorganizer.dto.UserProfileResponse;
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
    private UserProfileResponse profileUser;
    private List<QuestionResponse> questions;

    @BeforeEach
    void setUp() {
        currentUser = new User();
        currentUser.setId(1L);
        currentUser.setEmail("test@example.com");
        currentUser.setUsername("testuser");

        User profileEntity = new User();
        profileEntity.setId(2L);
        profileEntity.setEmail("profile@example.com");
        profileEntity.setUsername("profileuser");
        profileUser = UserProfileResponse.from(profileEntity);

        Question q1 = new Question();
        q1.setId(1L);
        q1.setTitle("Test Question 1");
        q1.setDifficulty(2);
        q1.setTopics(Arrays.asList("Array", "String"));
        q1.setPublic(true);

        questions = Arrays.asList(QuestionResponse.from(q1));
    }

    @Test
    void viewUserProfile_Success() throws Exception {
        when(userService.getProfileByEmail("test@example.com"))
                .thenReturn(UserProfileResponse.from(currentUser));
        when(userService.getProfileByUsername("profileuser")).thenReturn(profileUser);
        when(questionService.getPublicQuestionResponsesByUserId(2L)).thenReturn(questions);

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
        when(userService.getProfileByEmail("test@example.com"))
                .thenReturn(UserProfileResponse.from(currentUser));
        when(userService.getProfileByUsername("profileuser")).thenReturn(profileUser);
        when(questionService.getPublicQuestionResponsesByUserId(2L)).thenReturn(questions);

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
