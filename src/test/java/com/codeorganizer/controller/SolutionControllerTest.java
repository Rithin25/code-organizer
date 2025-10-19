package com.codeorganizer.controller;

import com.codeorganizer.entity.Question;
import com.codeorganizer.entity.Solution;
import com.codeorganizer.entity.User;
import com.codeorganizer.service.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oauth2Login;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@WebMvcTest(SolutionController.class)
class SolutionControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private SolutionService solutionService;

    @MockitoBean
    private CommentService commentService;

    @MockitoBean
    private UserService userService;

    @MockitoBean
    private QuestionService questionService;

    @MockitoBean
    private SolutionUpvoteService upvoteService;

    private User user;
    private Question question;
    private Solution solution;

    @BeforeEach
    void setUp() {
        user = new User();
        user.setId(1L);
        user.setEmail("test@example.com");
        user.setUsername("testuser");

        question = new Question();
        question.setId(1L);
        question.setTitle("Test Question");
        question.setUser(user);

        solution = new Solution();
        solution.setId(1L);
        solution.setDescription("Test solution");
        solution.setCode("System.out.println('Hello');");
        solution.setQuestion(question);
        solution.setUser(user);

        question.setSolution(solution);
    }

    @Test
    void viewSolution_Success() throws Exception {
        when(questionService.getQuestionByIdOrThrow(1L)).thenReturn(question);
        when(solutionService.getSolutionWithComments(1L)).thenReturn(solution);
        when(userService.findByEmail("test@example.com")).thenReturn(java.util.Optional.of(user));
        when(solutionService.isOwner(1L, user)).thenReturn(true);
        when(upvoteService.getUpvoteCount(1L)).thenReturn(5L);
        when(upvoteService.hasUserUpvoted(1L, user)).thenReturn(true);

        mockMvc.perform(get("/solution/1")
                        .with(oauth2Login().attributes(attrs -> attrs.put("email", "test@example.com"))))
                .andExpect(status().isOk())
                .andExpect(view().name("solution"))
                .andExpect(model().attributeExists("solution"))
                .andExpect(model().attributeExists("question"))
                .andExpect(model().attribute("isOwner", true))
                .andExpect(model().attribute("upvoteCount", 5L))
                .andExpect(model().attribute("hasUpvoted", true));
    }

    @Test
    void editSolution_Success() throws Exception {
        when(userService.getUserByEmailOrThrow("test@example.com")).thenReturn(user);
        when(solutionService.updateSolution(1L, "Updated description", "Updated code", user))
                .thenReturn(solution);

        mockMvc.perform(post("/solution/1/edit")
                        .param("description", "Updated description")
                        .param("code", "Updated code")
                        .with(csrf())
                        .with(oauth2Login().attributes(attrs -> attrs.put("email", "test@example.com"))))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/solution/1"));

        verify(solutionService).updateSolution(1L, "Updated description", "Updated code", user);
    }

    @Test
    void toggleUpvote_Success() throws Exception {
        when(userService.getUserByEmailOrThrow("test@example.com")).thenReturn(user);
        when(solutionService.getSolutionByIdOrThrow(1L)).thenReturn(solution);
        when(solutionService.canUserAccessSolution(1L, user)).thenReturn(true);
        when(upvoteService.toggleUpvote(1L, user)).thenReturn(true);
        when(upvoteService.getUpvoteCount(1L)).thenReturn(6L);

        mockMvc.perform(post("/solution/1/upvote")
                        .with(csrf())
                        .with(oauth2Login().attributes(attrs -> attrs.put("email", "test@example.com"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.upvoteCount").value(6))
                .andExpect(jsonPath("$.hasUpvoted").value(true));
    }

    @Test
    void addComment_Success() throws Exception {
        when(questionService.getQuestionByIdOrThrow(1L)).thenReturn(question);
        when(userService.getUserByEmailOrThrow("test@example.com")).thenReturn(user);
        when(solutionService.canUserAccessSolution(1L, user)).thenReturn(true);
        when(commentService.createComment("Test comment", user, solution))
                .thenReturn(createTestComment());

        mockMvc.perform(post("/solution/1/comment")
                        .param("content", "Test comment")
                        .with(csrf())
                        .with(oauth2Login().attributes(attrs -> attrs.put("email", "test@example.com"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value("Comment added successfully"));
    }

    private com.codeorganizer.entity.Comment createTestComment() {
        com.codeorganizer.entity.Comment comment = new com.codeorganizer.entity.Comment();
        comment.setId(1L);
        comment.setContent("Test comment");
        comment.setUser(user);
        comment.setSolution(solution);
        return comment;
    }
}
