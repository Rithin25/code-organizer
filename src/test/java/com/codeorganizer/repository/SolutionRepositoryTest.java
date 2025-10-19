package com.codeorganizer.repository;

import com.codeorganizer.entity.Solution;
import com.codeorganizer.entity.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
class SolutionRepositoryTest {

    @Autowired
    private TestEntityManager entityManager;

    @Autowired
    private SolutionRepository solutionRepository;

    private User user;
    private Solution solution;

    @BeforeEach
    void setUp() {
        user = new User();
        user.setEmail("test@example.com");
        user.setUsername("testuser");

        solution = new Solution();
        solution.setDescription("Test solution");
        solution.setCode("System.out.println('Hello World');");
        solution.setUser(user);

        entityManager.persist(user);
        entityManager.persist(solution);
        entityManager.flush();
    }

    @Test
    void findById_Found() {
        Optional<Solution> found = solutionRepository.findById(solution.getId());

        assertThat(found).isPresent();
        assertThat(found.get().getDescription()).isEqualTo("Test solution");
        assertThat(found.get().getCode()).isEqualTo("System.out.println('Hello World');");
    }

    @Test
    void findById_NotFound() {
        Optional<Solution> found = solutionRepository.findById(999L);

        assertThat(found).isEmpty();
    }

    @Test
    void save_Success() {
        Solution newSolution = new Solution();
        newSolution.setDescription("New solution");
        newSolution.setCode("System.out.println('New');");
        newSolution.setUser(user);

        Solution saved = solutionRepository.save(newSolution);

        assertThat(saved.getId()).isNotNull();
        assertThat(saved.getDescription()).isEqualTo("New solution");
    }

    @Test
    void delete_Success() {
        Long solutionId = solution.getId();

        solutionRepository.delete(solution);
        entityManager.flush();

        Optional<Solution> found = solutionRepository.findById(solutionId);
        assertThat(found).isEmpty();
    }

    @Test
    void existsById_True() {
        boolean exists = solutionRepository.existsById(solution.getId());

        assertThat(exists).isTrue();
    }

    @Test
    void existsById_False() {
        boolean exists = solutionRepository.existsById(999L);

        assertThat(exists).isFalse();
    }
}
