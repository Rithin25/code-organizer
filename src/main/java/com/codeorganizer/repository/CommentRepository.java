package com.codeorganizer.repository;

import com.codeorganizer.entity.Comment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

public interface CommentRepository extends JpaRepository<Comment, Long> {

    List<Comment> findBySolutionIdAndParentIsNullOrderByCreatedAtAsc(Long solutionId);

    List<Comment> findBySolutionId(Long solutionId);

    List<Comment> findByUserUsernameOrderByCreatedAtDesc(String username);

    List<Comment> findByParentIdOrderByCreatedAtAsc(Long parentId);

    long countBySolutionId(Long solutionId);

    List<Comment> findTop10BySolutionIdOrderByCreatedAtDesc(Long solutionId);

    @Modifying
    @Transactional
    @Query("DELETE FROM Comment c WHERE c.id = :commentId OR c.parent.id = :commentId")
    void deleteCommentAndReplies(@Param("commentId") Long commentId);
}
