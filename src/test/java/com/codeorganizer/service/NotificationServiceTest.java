package com.codeorganizer.service;

import com.codeorganizer.dto.NotificationPageResponse;
import com.codeorganizer.dto.NotificationResponse;
import com.codeorganizer.entity.Notification;
import com.codeorganizer.entity.NotificationType;
import com.codeorganizer.entity.User;
import com.codeorganizer.exception.BusinessException;
import com.codeorganizer.exception.ResourceNotFoundException;
import com.codeorganizer.repository.NotificationRepository;
import com.codeorganizer.repository.UserRepository;
import com.codeorganizer.messaging.ActivityEventType;
import com.codeorganizer.messaging.UserActivityEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class NotificationServiceTest {

    @Mock
    private NotificationRepository notificationRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private NotificationService notificationService;

    private User recipient;
    private User actor;
    private Notification notification;

    @BeforeEach
    void setUp() {
        recipient = user(1L, "recipient");
        actor = user(2L, "actor");

        notification = new Notification();
        notification.setId(10L);
        notification.setRecipient(recipient);
        notification.setActor(actor);
        notification.setType(NotificationType.COMMENT_ADDED);
        notification.setMessage("actor commented on your solution");
        notification.setTargetUrl("/solution/20");
        notification.setCreatedAt(LocalDateTime.of(2026, 10, 4, 12, 0));
    }

    @Test
    void createNotification_SavesNormalizedNotification() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(recipient));
        when(userRepository.findById(2L)).thenReturn(Optional.of(actor));
        when(notificationRepository.save(any(Notification.class)))
                .thenAnswer(invocation -> {
                    Notification saved = invocation.getArgument(0);
                    saved.setId(10L);
                    return saved;
                });

        NotificationResponse response = notificationService.createNotification(
                1L, 2L, NotificationType.COMMENT_ADDED,
                "  actor commented on your solution  ", "  /solution/20  ");

        ArgumentCaptor<Notification> captor = ArgumentCaptor.forClass(Notification.class);
        verify(notificationRepository).save(captor.capture());
        assertThat(captor.getValue().getRecipient()).isSameAs(recipient);
        assertThat(captor.getValue().getActor()).isSameAs(actor);
        assertThat(captor.getValue().getMessage()).isEqualTo("actor commented on your solution");
        assertThat(captor.getValue().getTargetUrl()).isEqualTo("/solution/20");
        assertThat(response.actorUsername()).isEqualTo("actor");
    }

    @Test
    void createNotification_MissingRecipient_ThrowsNotFound() {
        when(userRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> notificationService.createNotification(
                99L, null, NotificationType.SOLUTION_ADDED, "New solution", null))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("User not found with id: '99'");

        verify(notificationRepository, never()).save(any());
    }

    @Test
    void getNotifications_UnreadOnlyUsesRecipientScopedQuery() {
        PageRequest pageRequest = PageRequest.of(0, 20);
        when(notificationRepository.findByRecipientIdAndReadFalseOrderByCreatedAtDesc(1L, pageRequest))
                .thenReturn(new PageImpl<>(List.of(notification), pageRequest, 1));

        NotificationPageResponse response = notificationService.getNotifications(1L, true, 0, 20);

        assertThat(response.items()).hasSize(1);
        assertThat(response.totalElements()).isEqualTo(1);
        assertThat(response.items().get(0).id()).isEqualTo(10L);
    }

    @Test
    void getNotifications_InvalidPageSize_ThrowsBadRequestException() {
        assertThatThrownBy(() -> notificationService.getNotifications(1L, false, 0, 101))
                .isInstanceOf(BusinessException.class)
                .hasMessage("size must be between 1 and 100");
    }

    @Test
    void markAsRead_OwnedNotificationSetsReadTime() {
        when(notificationRepository.findByIdAndRecipientId(10L, 1L)).thenReturn(Optional.of(notification));

        NotificationResponse response = notificationService.markAsRead(10L, 1L);

        assertThat(response.read()).isTrue();
        assertThat(response.readAt()).isNotNull();
    }

    @Test
    void markAsRead_OtherUsersNotificationIsNotExposed() {
        when(notificationRepository.findByIdAndRecipientId(10L, 3L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> notificationService.markAsRead(10L, 3L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Notification not found with id: '10'");
    }

    @Test
    void createNotificationIfAbsent_DuplicateDeliveryOnlyCreatesOnce() {
        UserActivityEvent event = new UserActivityEvent(
                1, "event-1", ActivityEventType.COMMENT_ADDED, 2L, 1L,
                20L, 30L, 40L, null, "Two Sum",
                LocalDateTime.of(2026, 10, 4, 12, 0), null);
        when(notificationRepository.findBySourceEventId("event-1"))
                .thenReturn(Optional.empty(), Optional.of(notification));
        when(userRepository.findById(1L)).thenReturn(Optional.of(recipient));
        when(userRepository.findById(2L)).thenReturn(Optional.of(actor));

        notificationService.createNotificationIfAbsent(event);
        notificationService.createNotificationIfAbsent(event);

        ArgumentCaptor<Notification> captor = ArgumentCaptor.forClass(Notification.class);
        verify(notificationRepository).saveAndFlush(captor.capture());
        assertThat(captor.getValue().getSourceEventId()).isEqualTo("event-1");
        assertThat(captor.getValue().getCreatedAt()).isEqualTo(event.occurredAt());
    }

    private User user(Long id, String username) {
        User user = new User();
        user.setId(id);
        user.setUsername(username);
        user.setEmail(username + "@example.com");
        return user;
    }
}
