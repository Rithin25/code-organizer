package com.codeorganizer.repository;

import com.codeorganizer.entity.Comment;
import com.codeorganizer.entity.Solution;
import com.codeorganizer.entity.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
class CommentRepositoryTest {

    @Autowired
    private TestEntityManager entityManager;

    @Autowired
    private CommentRepository commentRepository;

    private User user;
    private Solution solution;
    private Comment comment1, comment2, reply1;

    @BeforeEach
    void setUp() {
        user = new User();
        user.setEmail("test@example.com");
        user.setUsername("testuser");

        solution = new Solution();
        solution.setDescription("Test solution");
        solution.setCode("System.out.println('test');");
        solution.setUser(user);

        entityManager.persist(user);
        entityManager.persist(solution);

        comment1 = new Comment();
        comment1.setContent("First comment");
        comment1.setUser(user);
        comment1.setSolution(solution);

        comment2 = new Comment();
        comment2.setContent("Second comment");
        comment2.setUser(user);
        comment2.setSolution(solution);

        entityManager.persist(comment1);
        entityManager.persist(comment2);

        reply1 = new Comment();
        reply1.setContent("Reply to first comment");
        reply1.setUser(user);
        reply1.setSolution(solution);
        reply1.setParent(comment1);

        entityManager.persist(reply1);
        entityManager.flush();
    }

    @Test
    void findBySolutionIdAndParentIsNullOrderByCreatedAtAsc_Success() {
        List<Comment> comments = commentRepository
                .findBySolutionIdAndParentIsNullOrderByCreatedAtAsc(solution.getId());

        assertThat(comments).hasSize(2);
        assertThat(comments).extracting(Comment::getContent)
                .containsExactly("First comment", "Second comment");
    }

    @Test
    void findBySolutionId_Success() {
        List<Comment> allComments = commentRepository.findBySolutionId(solution.getId());

        assertThat(allComments).hasSize(3); // 2 parent comments + 1 reply
    }

    @Test
    void findByUserUsernameOrderByCreatedAtDesc_Success() {
        List<Comment> userComments = commentRepository
                .findByUserUsernameOrderByCreatedAtDesc("testuser");

        assertThat(userComments).hasSize(3);
    }

    @Test
    void findByParentIdOrderByCreatedAtAsc_Success() {
        List<Comment> replies = commentRepository
                .findByParentIdOrderByCreatedAtAsc(comment1.getId());

        assertThat(replies).hasSize(1);
        assertThat(replies.get(0).getContent()).isEqualTo("Reply to first comment");
    }

    @Test
    void countBySolutionId_Success() {
        long count = commentRepository.countBySolutionId(solution.getId());

        assertThat(count).isEqualTo(3);
    }

    @Test
    void findTop10BySolutionIdOrderByCreatedAtDesc_Success() {
        List<Comment> recentComments = commentRepository
                .findTop10BySolutionIdOrderByCreatedAtDesc(solution.getId());

        assertThat(recentComments).hasSize(3);
    }
}
