package com.codeorganizer.repository;

import com.codeorganizer.entity.Notification;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface NotificationRepository extends JpaRepository<Notification, Long> {

    Page<Notification> findByRecipientIdOrderByCreatedAtDesc(Long recipientId, Pageable pageable);

    Page<Notification> findByRecipientIdAndReadFalseOrderByCreatedAtDesc(Long recipientId, Pageable pageable);

    Optional<Notification> findByIdAndRecipientId(Long id, Long recipientId);

    Optional<Notification> findBySourceEventId(String sourceEventId);

    long countByRecipientIdAndReadFalse(Long recipientId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            update Notification n
               set n.read = true,
                   n.readAt = :readAt,
                   n.version = n.version + 1
             where n.recipient.id = :recipientId
               and n.id in :notificationIds
               and n.read = false
            """)
    int markAsReadByIds(@Param("recipientId") Long recipientId,
                        @Param("notificationIds") List<Long> notificationIds,
                        @Param("readAt") LocalDateTime readAt);
}
