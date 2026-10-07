package com.codeorganizer.controller;

import com.codeorganizer.dto.CommentActionResponse;
import com.codeorganizer.dto.CommentRequest;
import com.codeorganizer.dto.QuestionResponse;
import com.codeorganizer.dto.SolutionRequest;
import com.codeorganizer.dto.SolutionResponse;
import com.codeorganizer.dto.SolutionViewResponse;
import com.codeorganizer.dto.UpvoteResponse;
import com.codeorganizer.dto.UserProfileResponse;
import com.codeorganizer.entity.Question;
import com.codeorganizer.entity.Solution;
import com.codeorganizer.entity.User;
import com.codeorganizer.exception.AccessDeniedException;
import com.codeorganizer.service.CommentService;
import com.codeorganizer.service.SolutionService;
import com.codeorganizer.service.SolutionUpvoteService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oauth2Login;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@WebMvcTest(SolutionController.class)
class SolutionControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private SolutionService solutionService;

    @MockitoBean
    private CommentService commentService;

    @MockitoBean
    private SolutionUpvoteService upvoteService;

    private SolutionViewResponse solutionView;

    @BeforeEach
    void setUp() {
        User user = new User();
        user.setId(1L);
        user.setEmail("test@example.com");
        user.setUsername("testuser");

        Question question = new Question();
        question.setId(1L);
        question.setTitle("Test Question");
        question.setDifficulty(2);
        question.setPublic(true);
        question.setUser(user);

        Solution solution = new Solution();
        solution.setId(1L);
        solution.setVersion(0L);
        solution.setDescription("Test solution");
        solution.setCode("System.out.println(\"Hello\");");
        solution.setQuestion(question);
        solution.setUser(user);
        question.setSolution(solution);

        solutionView = new SolutionViewResponse(
                QuestionResponse.from(question), SolutionResponse.from(solution),
                UserProfileResponse.from(user), true, true, 5L);
    }

    @Test
    void viewSolution_Success() throws Exception {
        when(solutionService.getSolutionView(1L, "test@example.com")).thenReturn(solutionView);

        mockMvc.perform(get("/solution/1")
                        .with(oauth2Login().attributes(attrs -> attrs.put("email", "test@example.com"))))
                .andExpect(status().isOk())
                .andExpect(view().name("solution"))
                .andExpect(model().attributeExists("solution", "question", "currentUser"))
                .andExpect(model().attribute("isOwner", true))
                .andExpect(model().attribute("upvoteCount", 5L))
                .andExpect(model().attribute("hasUpvoted", true));
    }

    @Test
    void viewSolution_PrivateQuestionForNonOwner_IsForbidden() throws Exception {
        when(solutionService.getSolutionView(1L, "test@example.com"))
                .thenThrow(new AccessDeniedException("This question is private"));

        mockMvc.perform(get("/solution/1")
                        .with(oauth2Login().attributes(attrs -> attrs.put("email", "test@example.com"))))
                .andExpect(status().isForbidden());
    }

    @Test
    void editSolution_Success() throws Exception {
        when(solutionService.updateSolution(eq(1L), any(SolutionRequest.class), eq("test@example.com")))
                .thenReturn(solutionView.solution());

        mockMvc.perform(post("/solution/1/edit")
                        .param("description", "Updated description")
                        .param("code", "Updated code")
                        .param("version", "0")
                        .with(csrf())
                        .with(oauth2Login().attributes(attrs -> attrs.put("email", "test@example.com"))))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/solution/1"));

        verify(solutionService).updateSolution(eq(1L), argThat(request ->
                        "Updated description".equals(request.getDescription())
                                && "Updated code".equals(request.getCode())
                                && Long.valueOf(0L).equals(request.getVersion())),
                eq("test@example.com"));
    }

    @Test
    void toggleUpvote_Success() throws Exception {
        when(upvoteService.toggleUpvote(1L, "test@example.com"))
                .thenReturn(new UpvoteResponse(true, 6L, true, "Upvote added"));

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
        when(commentService.addComment(eq(1L), any(CommentRequest.class), eq("test@example.com")))
                .thenReturn(new CommentActionResponse(true, "Comment added successfully", 1L,
                        "testuser", "Test comment", LocalDateTime.now(), null));

        mockMvc.perform(post("/solution/1/comment")
                        .param("content", "Test comment")
                        .with(csrf())
                        .with(oauth2Login().attributes(attrs -> attrs.put("email", "test@example.com"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value("Comment added successfully"));
    }

    @Test
    void addComment_BlankContent_ReturnsValidationError() throws Exception {
        mockMvc.perform(post("/solution/1/comment")
                        .param("content", "   ")
                        .with(csrf())
                        .with(oauth2Login().attributes(attrs -> attrs.put("email", "test@example.com"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Validation Failed"))
                .andExpect(jsonPath("$.fieldErrors.content").exists());

        verify(commentService, never()).addComment(eq(1L), any(CommentRequest.class), anyString());
    }
}
