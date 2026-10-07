package com.codeorganizer.repository;

import com.codeorganizer.entity.SolutionUpvote;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Repository
public interface SolutionUpvoteRepository extends JpaRepository<SolutionUpvote, Long> {

    Optional<SolutionUpvote> findBySolutionIdAndUserId(Long solutionId, Long userId);

    long countBySolutionId(Long solutionId);

    @Modifying
    @Transactional
    @Query("DELETE FROM SolutionUpvote s WHERE s.solution.id = :solutionId AND s.user.id = :userId")
    void deleteBySolutionIdAndUserId(@Param("solutionId") Long solutionId, @Param("userId") Long userId);

    @Modifying
    @Query("DELETE FROM SolutionUpvote s WHERE s.solution.id = :solutionId")
    void deleteBySolutionId(@Param("solutionId") Long solutionId);
}
