package com.codeorganizer.repository;

import com.codeorganizer.entity.Solution;
import com.codeorganizer.entity.SolutionUpvote;
import com.codeorganizer.entity.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
class SolutionUpvoteRepositoryTest {

    @Autowired
    private TestEntityManager entityManager;

    @Autowired
    private SolutionUpvoteRepository upvoteRepository;

    private User user1, user2;
    private Solution solution;
    private SolutionUpvote upvote1, upvote2;

    @BeforeEach
    void setUp() {
        user1 = new User();
        user1.setEmail("user1@example.com");
        user1.setUsername("user1");

        user2 = new User();
        user2.setEmail("user2@example.com");
        user2.setUsername("user2");

        solution = new Solution();
        solution.setDescription("Test solution");
        solution.setCode("System.out.println('test');");
        solution.setUser(user1);

        entityManager.persist(user1);
        entityManager.persist(user2);
        entityManager.persist(solution);

        upvote1 = new SolutionUpvote();
        upvote1.setSolution(solution);
        upvote1.setUser(user1);

        upvote2 = new SolutionUpvote();
        upvote2.setSolution(solution);
        upvote2.setUser(user2);

        entityManager.persist(upvote1);
        entityManager.persist(upvote2);
        entityManager.flush();
    }

    @Test
    void findBySolutionIdAndUserId_Found() {
        Optional<SolutionUpvote> found = upvoteRepository
                .findBySolutionIdAndUserId(solution.getId(), user1.getId());

        assertThat(found).isPresent();
        assertThat(found.get().getUser()).isEqualTo(user1);
        assertThat(found.get().getSolution()).isEqualTo(solution);
    }

    @Test
    void findBySolutionIdAndUserId_NotFound() {
        User user3 = new User();
        user3.setId(999L);

        Optional<SolutionUpvote> found = upvoteRepository
                .findBySolutionIdAndUserId(solution.getId(), 999L);

        assertThat(found).isEmpty();
    }

    @Test
    void countBySolutionId_Success() {
        long count = upvoteRepository.countBySolutionId(solution.getId());

        assertThat(count).isEqualTo(2);
    }

    @Test
    void deleteBySolutionIdAndUserId_Success() {
        upvoteRepository.deleteBySolutionIdAndUserId(solution.getId(), user1.getId());
        entityManager.flush();

        Optional<SolutionUpvote> found = upvoteRepository
                .findBySolutionIdAndUserId(solution.getId(), user1.getId());
        assertThat(found).isEmpty();

        // Verify user2's upvote still exists
        Optional<SolutionUpvote> user2Upvote = upvoteRepository
                .findBySolutionIdAndUserId(solution.getId(), user2.getId());
        assertThat(user2Upvote).isPresent();
    }
}
