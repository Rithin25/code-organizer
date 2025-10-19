package com.codeorganizer.controller;

import com.codeorganizer.config.TestConfig;
import com.codeorganizer.entity.Question;
import com.codeorganizer.entity.User;
import com.codeorganizer.service.QuestionService;
import com.codeorganizer.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Arrays;
import java.util.Collections;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oauth2Login;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(QuestionController.class)
class QuestionControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private QuestionService questionService;

    @MockitoBean
    private UserService userService;

    private User user;
    private Question question;

    @BeforeEach
    void setUp() {
        user = new User();
        user.setId(1L);
        user.setEmail("test@example.com");
        user.setUsername("testuser");

        question = new Question();
        question.setId(1L);
        question.setTitle("Test Question");
        question.setDifficulty(2);
        question.setPublic(true);
        question.setUser(user);
    }

    @Test
    void listQuestions_Success() throws Exception {
        when(userService.getUserByEmailOrThrow("test@example.com")).thenReturn(user);
        when(questionService.getQuestionsByUserWithFilters(eq(user), any(), any(), any()))
                .thenReturn(Collections.singletonList(question));

        mockMvc.perform(get("/questions")
                        .with(oauth2Login().attributes(attrs -> attrs.put("email", "test@example.com"))))
                .andExpect(status().isOk())
                .andExpect(view().name("home"))
                .andExpect(model().attributeExists("questions"))
                .andExpect(model().attributeExists("user"));
    }

    @Test
    void showCreateForm_Success() throws Exception {
        when(userService.getUserByEmailOrThrow("test@example.com")).thenReturn(user);

        mockMvc.perform(get("/questions/new")
                        .with(oauth2Login().attributes(attrs -> attrs.put("email", "test@example.com"))))
                .andExpect(status().isOk())
                .andExpect(view().name("question-form"))
                .andExpect(model().attributeExists("question"))
                .andExpect(model().attributeExists("user"));
    }

    @Test
    void saveQuestion_Success() throws Exception {
        when(userService.findByEmail("test@example.com")).thenReturn(Optional.of(user));
        when(questionService.createQuestion(any(Question.class), any(), eq(true), eq(user)))
                .thenReturn(question);

        mockMvc.perform(post("/questions")
                        .param("title", "New Question")
                        .param("difficulty", "2")
                        .param("questionUrl", "https://example.com")
                        .param("topics", "Array", "String")
                        .param("public", "true")
                        .with(csrf())
                        .with(oauth2Login().attributes(attrs -> attrs.put("email", "test@example.com"))))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/questions"));

        verify(questionService).createQuestion(any(Question.class), eq(Arrays.asList("Array", "String")), eq(true), eq(user));
    }

    @Test
    void deleteQuestion_Success() throws Exception {
        when(userService.getUserByEmailOrThrow("test@example.com")).thenReturn(user);
        doNothing().when(questionService).deleteQuestion(1L, user);

        mockMvc.perform(post("/questions/1/delete")
                        .with(csrf())
                        .with(oauth2Login().attributes(attrs -> attrs.put("email", "test@example.com"))))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/questions"));

        verify(questionService).deleteQuestion(1L, user);
    }

    @Test
    void togglePrivacy_Success() throws Exception {
        when(userService.getUserByEmailOrThrow("test@example.com")).thenReturn(user);
        question.setPublic(false);
        when(questionService.toggleQuestionPrivacy(1L, user)).thenReturn(question);

        mockMvc.perform(post("/questions/1/togglePrivacy")
                        .with(csrf())
                        .with(oauth2Login().attributes(attrs -> attrs.put("email", "test@example.com"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.newPrivacy").value(false));
    }
}
