package com.codeorganizer.repository;

import com.codeorganizer.entity.Question;
import com.codeorganizer.entity.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;

import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
class QuestionRepositoryTest {

    @Autowired
    private TestEntityManager entityManager;

    @Autowired
    private QuestionRepository questionRepository;

    private User user1;
    private User user2;
    private Question question1;
    private Question question2;
    private Question question3;

    @BeforeEach
    void setUp() {
        user1 = new User();
        user1.setEmail("user1@example.com");
        user1.setUsername("user1");

        user2 = new User();
        user2.setEmail("user2@example.com");
        user2.setUsername("user2");

        entityManager.persist(user1);
        entityManager.persist(user2);

        question1 = new Question();
        question1.setTitle("Array Question");
        question1.setDifficulty(2);
        question1.setUser(user1);
        question1.setPublic(true);
        question1.setTopics(Arrays.asList("Array", "String"));

        question2 = new Question();
        question2.setTitle("Tree Question");
        question2.setDifficulty(3);
        question2.setUser(user1);
        question2.setPublic(false);
        question2.setTopics(Arrays.asList("Tree", "Graph"));

        question3 = new Question();
        question3.setTitle("Dynamic Programming");
        question3.setDifficulty(2);
        question3.setUser(user2);
        question3.setPublic(true);
        question3.setTopics(Arrays.asList("Dynamic Programming"));

        entityManager.persist(question1);
        entityManager.persist(question2);
        entityManager.persist(question3);
        entityManager.flush();
    }

    @Test
    void findByUser_Success() {
        List<Question> questions = questionRepository.findByUser(user1);

        assertThat(questions).hasSize(2);
        assertThat(questions).extracting(Question::getTitle)
                .containsExactlyInAnyOrder("Array Question", "Tree Question");
    }

    @Test
    void findByUserAndDifficulty_Success() {
        List<Question> questions = questionRepository.findByUserAndDifficulty(user1, 2);

        assertThat(questions).hasSize(1);
        assertThat(questions.get(0).getTitle()).isEqualTo("Array Question");
    }

    @Test
    void findByUserAndTitleContainingIgnoreCase_Success() {
        List<Question> questions = questionRepository.findByUserAndTitleContainingIgnoreCase(user1, "array");

        assertThat(questions).hasSize(1);
        assertThat(questions.get(0).getTitle()).isEqualTo("Array Question");
    }

    @Test
    void findByUserWithFilters_TitleAndDifficulty() {
        List<Question> questions = questionRepository.findByUserWithTitleAndDifficulty(user1, "array", 2);

        assertThat(questions).hasSize(1);
        assertThat(questions.get(0).getTitle()).isEqualTo("Array Question");
    }

    @Test
    void findByUserWithAllFilters_Success() {
        List<Question> questions = questionRepository.findByUserWithAllFilters(
                user1, "array", 2, Arrays.asList("Array"));

        assertThat(questions).hasSize(1);
        assertThat(questions.get(0).getTitle()).isEqualTo("Array Question");
    }

    @Test
    void findAllPublicQuestions_Success() {
        List<Question> questions = questionRepository.findAllPublicQuestions();

        assertThat(questions).hasSize(2);
        assertThat(questions).extracting(Question::getTitle)
                .containsExactlyInAnyOrder("Array Question", "Dynamic Programming");
    }

    @Test
    void findPublicQuestionsByUser_Success() {
        List<Question> questions = questionRepository.findPublicQuestionsByUser(user1);

        assertThat(questions).hasSize(1);
        assertThat(questions.get(0).getTitle()).isEqualTo("Array Question");
    }

    @Test
    void findPublicQuestionsByUserId_Success() {
        List<Question> questions = questionRepository.findPublicQuestionsByUserId(user1.getId());

        assertThat(questions).hasSize(1);
        assertThat(questions.get(0).getTitle()).isEqualTo("Array Question");
    }

    @Test
    void countByUser_Success() {
        long count = questionRepository.countByUser(user1);

        assertThat(count).isEqualTo(2);
    }

    @Test
    void countPublicQuestionsByUser_Success() {
        long count = questionRepository.countPublicQuestionsByUser(user1);

        assertThat(count).isEqualTo(1);
    }
}
