package com.codeorganizer.service;

import com.codeorganizer.config.CacheNames;
import com.codeorganizer.dto.NotificationPageResponse;
import com.codeorganizer.dto.NotificationResponse;
import com.codeorganizer.entity.Notification;
import com.codeorganizer.entity.NotificationType;
import com.codeorganizer.entity.User;
import com.codeorganizer.exception.BusinessException;
import com.codeorganizer.exception.ResourceNotFoundException;
import com.codeorganizer.messaging.ActivityEventType;
import com.codeorganizer.messaging.UserActivityEvent;
import com.codeorganizer.repository.NotificationRepository;
import com.codeorganizer.repository.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

@Service
@Transactional
public class NotificationService {

    private static final int MAX_PAGE_SIZE = 100;
    private static final int MAX_MESSAGE_LENGTH = 500;
    private static final int MAX_TARGET_URL_LENGTH = 500;

    private final NotificationRepository notificationRepository;
    private final UserRepository userRepository;

    public NotificationService(NotificationRepository notificationRepository,
                               UserRepository userRepository) {
        this.notificationRepository = notificationRepository;
        this.userRepository = userRepository;
    }

    /**
     * Internal creation boundary for synchronous producers or a future Kafka consumer.
     */
    @CacheEvict(cacheNames = CacheNames.UNREAD_NOTIFICATION_COUNTS, key = "#recipientId")
    public NotificationResponse createNotification(Long recipientId,
                                                   Long actorId,
                                                   NotificationType type,
                                                   String message,
                                                   String targetUrl) {
        User recipient = userRepository.findById(recipientId)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", recipientId));
        User actor = actorId == null ? null : userRepository.findById(actorId)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", actorId));

        Notification notification = new Notification();
        notification.setRecipient(recipient);
        notification.setActor(actor);
        notification.setType(requireType(type));
        notification.setMessage(requireText(message, "message", MAX_MESSAGE_LENGTH));
        notification.setTargetUrl(optionalText(targetUrl, "targetUrl", MAX_TARGET_URL_LENGTH));

        return toResponse(notificationRepository.save(notification));
    }

    @CacheEvict(cacheNames = CacheNames.UNREAD_NOTIFICATION_COUNTS,
            key = "#event == null ? '' : #event.targetUserId()")
    public void createNotificationIfAbsent(UserActivityEvent event) {
        if (event == null || event.eventId() == null || event.eventId().isBlank()) {
            throw new BusinessException("eventId is required", "INVALID_NOTIFICATION_EVENT");
        }
        if (notificationRepository.findBySourceEventId(event.eventId()).isPresent()) {
            return;
        }

        User recipient = userRepository.findById(event.targetUserId())
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", event.targetUserId()));
        User actor = event.actorId() == null ? null : userRepository.findById(event.actorId())
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", event.actorId()));

        Notification notification = new Notification();
        notification.setSourceEventId(event.eventId());
        notification.setRecipient(recipient);
        notification.setActor(actor);
        notification.setType(notificationType(event.eventType()));
        notification.setMessage(requireText(notificationMessage(event, actor), "message", MAX_MESSAGE_LENGTH));
        notification.setTargetUrl(optionalText(activityTargetUrl(event), "targetUrl", MAX_TARGET_URL_LENGTH));
        notification.setCreatedAt(event.occurredAt() == null ? LocalDateTime.now() : event.occurredAt());
        notificationRepository.saveAndFlush(notification);
    }

    @Transactional(readOnly = true)
    public NotificationPageResponse getNotifications(Long recipientId,
                                                     boolean unreadOnly,
                                                     int page,
                                                     int size) {
        validatePage(page, size);
        PageRequest pageRequest = PageRequest.of(page, size);
        Page<Notification> notifications = unreadOnly
                ? notificationRepository.findByRecipientIdAndReadFalseOrderByCreatedAtDesc(recipientId, pageRequest)
                : notificationRepository.findByRecipientIdOrderByCreatedAtDesc(recipientId, pageRequest);

        return new NotificationPageResponse(
                notifications.getContent().stream().map(this::toResponse).toList(),
                notifications.getNumber(),
                notifications.getSize(),
                notifications.getTotalElements(),
                notifications.getTotalPages());
    }

    @Transactional(readOnly = true)
    @Cacheable(cacheNames = CacheNames.UNREAD_NOTIFICATION_COUNTS, key = "#recipientId", sync = true)
    public long getUnreadCount(Long recipientId) {
        return notificationRepository.countByRecipientIdAndReadFalse(recipientId);
    }

    @CacheEvict(cacheNames = CacheNames.UNREAD_NOTIFICATION_COUNTS, key = "#recipientId")
    public NotificationResponse markAsRead(Long notificationId, Long recipientId) {
        Notification notification = notificationRepository.findByIdAndRecipientId(notificationId, recipientId)
                .orElseThrow(() -> new ResourceNotFoundException("Notification", "id", notificationId));

        if (!notification.isRead()) {
            notification.setRead(true);
            notification.setReadAt(LocalDateTime.now());
        }
        return toResponse(notification);
    }

    @CacheEvict(cacheNames = CacheNames.UNREAD_NOTIFICATION_COUNTS, key = "#recipientId")
    public int markLoadedAsRead(Long recipientId, List<Long> notificationIds) {
        if (notificationIds == null || notificationIds.isEmpty()) {
            throw new BusinessException("notificationIds must not be empty", "INVALID_NOTIFICATION_IDS");
        }
        if (notificationIds.size() > 100 || notificationIds.stream().anyMatch(id -> id == null || id <= 0)) {
            throw new BusinessException("notificationIds must contain between 1 and 100 positive IDs",
                    "INVALID_NOTIFICATION_IDS");
        }
        List<Long> distinctIds = notificationIds.stream().distinct().toList();
        return notificationRepository.markAsReadByIds(recipientId, distinctIds, LocalDateTime.now());
    }

    private NotificationResponse toResponse(Notification notification) {
        User actor = notification.getActor();
        return new NotificationResponse(
                notification.getId(),
                notification.getType(),
                notification.getMessage(),
                notification.getTargetUrl(),
                notification.isRead(),
                withServerOffset(notification.getCreatedAt()),
                withServerOffset(notification.getReadAt()),
                actor == null ? null : actor.getId(),
                actor == null ? null : actor.getUsername());
    }

    private java.time.OffsetDateTime withServerOffset(LocalDateTime value) {
        return value == null ? null : value.atZone(ZoneId.systemDefault()).toOffsetDateTime();
    }

    private void validatePage(int page, int size) {
        if (page < 0) {
            throw new BusinessException("page must be zero or greater", "INVALID_PAGE");
        }
        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw new BusinessException("size must be between 1 and " + MAX_PAGE_SIZE, "INVALID_PAGE_SIZE");
        }
    }

    private NotificationType notificationType(ActivityEventType eventType) {
        if (eventType == null) {
            throw new BusinessException("eventType is required", "INVALID_ACTIVITY_EVENT");
        }
        return NotificationType.valueOf(eventType.name());
    }

    private String notificationMessage(UserActivityEvent event, User actor) {
        String actorName = actor == null ? "Someone" : actor.getUsername();
        String baseMessage = switch (event.eventType()) {
            case SOLUTION_ADDED -> actorName + " added a solution";
            case COMMENT_ADDED -> actorName + " commented on your solution";
            case COMMENT_REPLIED -> actorName + " replied to your comment";
            case SOLUTION_UPVOTED -> actorName + " upvoted your solution";
        };
        return event.questionTitle() == null || event.questionTitle().isBlank()
                ? baseMessage
                : baseMessage + " for \u201c" + event.questionTitle().trim() + "\u201d";
    }

    private String activityTargetUrl(UserActivityEvent event) {
        return event.questionId() == null ? null : "/solution/" + event.questionId();
    }

    private NotificationType requireType(NotificationType type) {
        if (type == null) {
            throw new BusinessException("type is required", "INVALID_NOTIFICATION");
        }
        return type;
    }

    private String requireText(String value, String field, int maxLength) {
        String normalized = value == null ? null : value.trim();
        if (normalized == null || normalized.isEmpty()) {
            throw new BusinessException(field + " is required", "INVALID_NOTIFICATION");
        }
        if (normalized.length() > maxLength) {
            throw new BusinessException(field + " must not exceed " + maxLength + " characters",
                    "INVALID_NOTIFICATION");
        }
        return normalized;
    }

    private String optionalText(String value, String field, int maxLength) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String normalized = value.trim();
        if (normalized.length() > maxLength) {
            throw new BusinessException(field + " must not exceed " + maxLength + " characters",
                    "INVALID_NOTIFICATION");
        }
        return normalized;
    }
}
