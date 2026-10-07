package com.codeorganizer.repository;

import com.codeorganizer.entity.Comment;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface CommentRepository extends JpaRepository<Comment, Long> {

    List<Comment> findBySolutionIdAndParentIsNullOrderByCreatedAtAsc(Long solutionId);

    List<Comment> findBySolutionId(Long solutionId);

    List<Comment> findByUserUsernameOrderByCreatedAtDesc(String username);

    List<Comment> findByParentIdOrderByCreatedAtAsc(Long parentId);

    long countBySolutionId(Long solutionId);

    List<Comment> findTop10BySolutionIdOrderByCreatedAtDesc(Long solutionId);

}
