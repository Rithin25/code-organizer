package com.codeorganizer.integration;

import com.codeorganizer.entity.*;
import com.codeorganizer.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oauth2Login;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class CommentIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private QuestionRepository questionRepository;

    @Autowired
    private SolutionRepository solutionRepository;

    @Autowired
    private CommentRepository commentRepository;

    private User testUser;
    private Question testQuestion;
    private Solution testSolution;

    @BeforeEach
    void setUp() {
        testUser = new User();
        testUser.setEmail("integration@test.com");
        testUser.setUsername("integrationuser");
        testUser = userRepository.save(testUser);

        testQuestion = new Question();
        testQuestion.setTitle("Integration Test Question");
        testQuestion.setDifficulty(2);
        testQuestion.setUser(testUser);
        testQuestion.setPublic(true);
        // Use mutable list instead of Arrays.asList
        testQuestion.setTopics(new ArrayList<>(Arrays.asList("Array")));
        testQuestion = questionRepository.save(testQuestion);

        testSolution = new Solution();
        testSolution.setDescription("Test solution description");
        testSolution.setCode("System.out.println('Hello');");
        testSolution.setUser(testUser);
        testSolution.setQuestion(testQuestion);
        testSolution = solutionRepository.save(testSolution);

        testQuestion.setSolution(testSolution);
        testQuestion = questionRepository.save(testQuestion);
    }


    @Test
    void addComment_EndToEnd_Success() throws Exception {
        mockMvc.perform(post("/solution/" + testQuestion.getId() + "/comment")
                        .param("content", "This is a test comment")
                        .with(csrf())
                        .with(oauth2Login().attributes(attrs -> attrs.put("email", "integration@test.com"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value("Comment added successfully"));

        // Verify in database
        assertThat(commentRepository.findBySolutionId(testSolution.getId())).hasSize(1);
        Comment savedComment = commentRepository.findBySolutionId(testSolution.getId()).get(0);
        assertThat(savedComment.getContent()).isEqualTo("This is a test comment");
        assertThat(savedComment.getUser()).isEqualTo(testUser);
    }

    @Test
    void addReply_EndToEnd_Success() throws Exception {
        // First add a parent comment
        Comment parentComment = new Comment();
        parentComment.setContent("Parent comment");
        parentComment.setUser(testUser);
        parentComment.setSolution(testSolution);
        parentComment = commentRepository.save(parentComment);

        // Add reply
        mockMvc.perform(post("/solution/" + testQuestion.getId() + "/comment")
                        .param("content", "This is a reply")
                        .param("parentId", parentComment.getId().toString())
                        .with(csrf())
                        .with(oauth2Login().attributes(attrs -> attrs.put("email", "integration@test.com"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        // Verify reply in database
        assertThat(commentRepository.findBySolutionId(testSolution.getId())).hasSize(2);
        Comment reply = commentRepository.findByParentIdOrderByCreatedAtAsc(parentComment.getId()).get(0);
        assertThat(reply.getContent()).isEqualTo("This is a reply");
        assertThat(reply.getParent()).isEqualTo(parentComment);
    }
}
