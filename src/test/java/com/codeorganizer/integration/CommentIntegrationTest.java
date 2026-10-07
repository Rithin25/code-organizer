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

    @Autowired
    private OutboxEventRepository outboxEventRepository;

    private User testUser;
    private User solutionOwner;
    private Question testQuestion;
    private Solution testSolution;

    @BeforeEach
    void setUp() {
        testUser = new User();
        testUser.setEmail("integration@test.com");
        testUser.setUsername("integrationuser");
        testUser = userRepository.save(testUser);

        solutionOwner = new User();
        solutionOwner.setEmail("owner-integration@test.com");
        solutionOwner.setUsername("integrationowner");
        solutionOwner = userRepository.save(solutionOwner);

        testQuestion = new Question();
        testQuestion.setTitle("Integration Test Question");
        testQuestion.setDifficulty(2);
        testQuestion.setUser(solutionOwner);
        testQuestion.setPublic(true);
        // Use mutable list instead of Arrays.asList
        testQuestion.setTopics(new ArrayList<>(Arrays.asList("Array")));
        testQuestion = questionRepository.save(testQuestion);

        testSolution = new Solution();
        testSolution.setDescription("Test solution description");
        testSolution.setCode("System.out.println('Hello');");
        testSolution.setUser(solutionOwner);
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
        assertThat(outboxEventRepository.findAll()).singleElement().satisfies(event -> {
            assertThat(event.getStatus()).isEqualTo(OutboxStatus.PENDING);
            assertThat(event.getAggregateId()).isEqualTo(solutionOwner.getId().toString());
            assertThat(event.getPayload()).contains("COMMENT_ADDED");
        });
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

    @Test
    void deleteComment_PreservesRepliesAndCreatesTombstone() throws Exception {
        Comment parent = new Comment();
        parent.setContent("Original parent content");
        parent.setUser(testUser);
        parent.setSolution(testSolution);
        parent = commentRepository.save(parent);

        Comment reply = new Comment();
        reply.setContent("Reply from another user");
        reply.setUser(solutionOwner);
        reply.setSolution(testSolution);
        reply.setParent(parent);
        reply = commentRepository.save(reply);

        mockMvc.perform(post("/solution/comment/" + parent.getId() + "/delete")
                        .with(csrf())
                        .with(oauth2Login().attributes(attrs -> attrs.put("email", "integration@test.com"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        commentRepository.flush();
        Comment deletedParent = commentRepository.findById(parent.getId()).orElseThrow();
        Comment preservedReply = commentRepository.findById(reply.getId()).orElseThrow();

        assertThat(deletedParent.isDeleted()).isTrue();
        assertThat(deletedParent.getDeletedAt()).isNotNull();
        assertThat(deletedParent.getContent()).isEqualTo("This comment was deleted.");
        assertThat(preservedReply.getContent()).isEqualTo("Reply from another user");
        assertThat(preservedReply.getParent().getId()).isEqualTo(parent.getId());
    }
}
