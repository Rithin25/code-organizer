package com.codeorganizer.integration;

import com.codeorganizer.entity.Question;
import com.codeorganizer.entity.User;
import com.codeorganizer.repository.QuestionRepository;
import com.codeorganizer.repository.UserRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oauth2Login;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class QuestionIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private QuestionRepository questionRepository;

    @Autowired
    private ObjectMapper objectMapper;

    private User testUser;

    @BeforeEach
    void setUp() {
        testUser = new User();
        testUser.setEmail("integration@test.com");
        testUser.setUsername("integrationuser");
        testUser = userRepository.saveAndFlush(testUser);
    }

    @Test
    void createQuestion_EndToEnd_Success() throws Exception {
        mockMvc.perform(post("/questions")
                        .param("title", "Integration Test Question")
                        .param("difficulty", "3")
                        .param("questionUrl", "https://leetcode.com/test")
                        .param("topics", "Array", "String")
                        .param("publicQuestion", "true")
                        .with(csrf())
                        .with(oauth2Login().attributes(attrs -> attrs.put("email", "integration@test.com"))))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/questions"));

        // Verify in database
        Question savedQuestion = questionRepository.findByUser(testUser).get(0);
        assertThat(savedQuestion.getTitle()).isEqualTo("Integration Test Question");
        assertThat(savedQuestion.getDifficulty()).isEqualTo(3);
        assertThat(savedQuestion.isPublic()).isTrue();
        assertThat(savedQuestion.getTopics()).containsExactly("Array", "String");
    }

    @Test
    void updateQuestion_EndToEnd_Success() throws Exception {
        // Create initial question
        Question question = new Question();
        question.setTitle("Original Title");
        question.setDifficulty(2);
        question.setUser(testUser);
        question.setPublic(false);
        question.setTopics(Arrays.asList("Tree"));
        question = questionRepository.saveAndFlush(question);

        // Update question
        mockMvc.perform(post("/questions/" + question.getId())
                        .param("title", "Updated Title")
                        .param("difficulty", "4")
                        .param("questionUrl", "https://updated.com")
                        .param("topics", "Graph", "Tree")
                        .param("publicQuestion", "true")
                        .param("version", String.valueOf(question.getVersion()))
                        .with(csrf())
                        .with(oauth2Login().attributes(attrs -> attrs.put("email", "integration@test.com"))))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/questions"));

        // Verify updates
        Question updatedQuestion = questionRepository.findById(question.getId()).get();
        assertThat(updatedQuestion.getTitle()).isEqualTo("Updated Title");
        assertThat(updatedQuestion.getDifficulty()).isEqualTo(4);
        assertThat(updatedQuestion.isPublic()).isTrue();
        assertThat(updatedQuestion.getTopics()).containsExactly("Graph", "Tree");
    }

    @Test
    void deleteQuestion_EndToEnd_Success() throws Exception {
        // Create question
        Question question = new Question();
        question.setTitle("To Be Deleted");
        question.setDifficulty(1);
        question.setUser(testUser);
        question.setPublic(true);
        question = questionRepository.save(question);

        Long questionId = question.getId();

        // Delete question
        mockMvc.perform(post("/questions/" + questionId + "/delete")
                        .with(csrf())
                        .with(oauth2Login().attributes(attrs -> attrs.put("email", "integration@test.com"))))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/questions"));

        // Verify deletion
        assertThat(questionRepository.findById(questionId)).isEmpty();
    }

    @Test
    void togglePrivacy_EndToEnd_Success() throws Exception {
        // Create public question
        Question question = new Question();
        question.setTitle("Privacy Toggle Test");
        question.setDifficulty(2);
        question.setUser(testUser);
        question.setPublic(true);
        question = questionRepository.save(question);

        // Toggle to private
        mockMvc.perform(post("/questions/" + question.getId() + "/togglePrivacy")
                        .with(csrf())
                        .with(oauth2Login().attributes(attrs -> attrs.put("email", "integration@test.com"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.newPrivacy").value(false));

        // Verify privacy changed
        Question updatedQuestion = questionRepository.findById(question.getId()).get();
        assertThat(updatedQuestion.isPublic()).isFalse();
    }

    @Test
    void listQuestions_WithFilters_Success() throws Exception {
        // Create test questions
        Question q1 = createTestQuestion("Array Problem", 2, Arrays.asList("Array"), true);
        Question q2 = createTestQuestion("String Problem", 3, Arrays.asList("String"), true);
        Question q3 = createTestQuestion("Tree Problem", 2, Arrays.asList("Tree"), false);

        questionRepository.saveAll(Arrays.asList(q1, q2, q3));

        // Test filtering by difficulty
        mockMvc.perform(get("/questions")
                        .param("difficulty", "2")
                        .with(oauth2Login().attributes(attrs -> attrs.put("email", "integration@test.com"))))
                .andExpect(status().isOk())
                .andExpect(view().name("home"))
                .andExpect(model().attributeExists("questions"));

        // Test filtering by search term
        mockMvc.perform(get("/questions")
                        .param("search", "Array")
                        .with(oauth2Login().attributes(attrs -> attrs.put("email", "integration@test.com"))))
                .andExpect(status().isOk())
                .andExpect(model().attributeExists("questions"));
    }

    private Question createTestQuestion(String title, int difficulty, List<String> topics, boolean isPublic) {
        Question question = new Question();
        question.setTitle(title);
        question.setDifficulty(difficulty);
        question.setTopics(topics);
        question.setPublic(isPublic);
        question.setUser(testUser);
        return question;
    }
}
