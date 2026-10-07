package com.codeorganizer.repository;

import com.codeorganizer.entity.OutboxEvent;
import com.codeorganizer.entity.OutboxStatus;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface OutboxEventRepository extends JpaRepository<OutboxEvent, String> {

    long countByStatus(OutboxStatus status);

    @Query("""
            select e from OutboxEvent e
             where e.status = :status
               and e.nextAttemptAt <= :now
             order by e.createdAt asc
            """)
    List<OutboxEvent> findPublishable(@Param("status") OutboxStatus status,
                                      @Param("now") LocalDateTime now,
                                      Pageable pageable);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            update OutboxEvent e
               set e.status = :processing,
                   e.claimedBy = :workerId,
                   e.claimedAt = :now,
                   e.version = e.version + 1
             where e.id = :eventId
               and e.status = :pending
               and e.nextAttemptAt <= :now
            """)
    int claim(@Param("eventId") String eventId,
              @Param("workerId") String workerId,
              @Param("now") LocalDateTime now,
              @Param("pending") OutboxStatus pending,
              @Param("processing") OutboxStatus processing);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            update OutboxEvent e
               set e.status = :published,
                   e.publishedAt = :now,
                   e.claimedBy = null,
                   e.claimedAt = null,
                   e.lastError = null,
                   e.version = e.version + 1
             where e.id = :eventId
               and e.status = :processing
               and e.claimedBy = :workerId
            """)
    int markPublished(@Param("eventId") String eventId,
                      @Param("workerId") String workerId,
                      @Param("now") LocalDateTime now,
                      @Param("processing") OutboxStatus processing,
                      @Param("published") OutboxStatus published);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            update OutboxEvent e
               set e.status = :pending,
                   e.attempts = :attempts,
                   e.nextAttemptAt = :nextAttemptAt,
                   e.claimedBy = null,
                   e.claimedAt = null,
                   e.lastError = :lastError,
                   e.version = e.version + 1
             where e.id = :eventId
               and e.status = :processing
               and e.claimedBy = :workerId
            """)
    int markFailed(@Param("eventId") String eventId,
                   @Param("workerId") String workerId,
                   @Param("attempts") int attempts,
                   @Param("nextAttemptAt") LocalDateTime nextAttemptAt,
                   @Param("lastError") String lastError,
                   @Param("pending") OutboxStatus pending,
                   @Param("processing") OutboxStatus processing);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            update OutboxEvent e
               set e.status = :pending,
                   e.attempts = e.attempts + 1,
                   e.nextAttemptAt = :now,
                   e.claimedBy = null,
                   e.claimedAt = null,
                   e.lastError = 'Publisher claim expired',
                   e.version = e.version + 1
             where e.status = :processing
               and e.claimedAt < :claimCutoff
            """)
    int releaseExpiredClaims(@Param("now") LocalDateTime now,
                             @Param("claimCutoff") LocalDateTime claimCutoff,
                             @Param("pending") OutboxStatus pending,
                             @Param("processing") OutboxStatus processing);
}
