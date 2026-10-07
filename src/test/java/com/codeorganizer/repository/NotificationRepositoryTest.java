package com.codeorganizer.repository;

import com.codeorganizer.entity.Notification;
import com.codeorganizer.entity.NotificationType;
import com.codeorganizer.entity.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.data.domain.PageRequest;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
class NotificationRepositoryTest {

    @Autowired
    private TestEntityManager entityManager;

    @Autowired
    private NotificationRepository notificationRepository;

    private User recipient;
    private User otherUser;
    private Notification unread;

    @BeforeEach
    void setUp() {
        recipient = persistUser("recipient");
        otherUser = persistUser("other");

        unread = persistNotification(recipient, otherUser, "Unread", false,
                LocalDateTime.of(2026, 10, 4, 12, 0));
        persistNotification(recipient, otherUser, "Read", true,
                LocalDateTime.of(2026, 10, 4, 11, 0));
        persistNotification(otherUser, recipient, "Other user's", false,
                LocalDateTime.of(2026, 10, 4, 13, 0));
        entityManager.flush();
        entityManager.clear();
    }

    @Test
    void unreadQueriesAreScopedToRecipient() {
        assertThat(notificationRepository.countByRecipientIdAndReadFalse(recipient.getId())).isEqualTo(1);
        assertThat(notificationRepository
                .findByRecipientIdAndReadFalseOrderByCreatedAtDesc(recipient.getId(), PageRequest.of(0, 20))
                .getContent())
                .extracting(Notification::getMessage)
                .containsExactly("Unread");
    }

    @Test
    void findByIdAndRecipientId_DoesNotExposeAnotherUsersNotification() {
        assertThat(notificationRepository.findByIdAndRecipientId(unread.getId(), otherUser.getId())).isEmpty();
        assertThat(notificationRepository.findByIdAndRecipientId(unread.getId(), recipient.getId())).isPresent();
    }

    @Test
    void markAsReadByIds_OnlyChangesSelectedRecipientsNotifications() {
        Notification notSelected = persistNotification(recipient, otherUser, "Not selected", false,
                LocalDateTime.of(2026, 10, 4, 13, 30));
        entityManager.flush();
        entityManager.clear();

        int updated = notificationRepository.markAsReadByIds(recipient.getId(), List.of(unread.getId()),
                LocalDateTime.of(2026, 10, 4, 14, 0));

        assertThat(updated).isEqualTo(1);
        assertThat(notificationRepository.countByRecipientIdAndReadFalse(recipient.getId())).isEqualTo(1);
        assertThat(notificationRepository.countByRecipientIdAndReadFalse(otherUser.getId())).isEqualTo(1);
        Notification updatedNotification = notificationRepository.findById(unread.getId()).orElseThrow();
        assertThat(updatedNotification.isRead()).isTrue();
        assertThat(updatedNotification.getReadAt()).isEqualTo(LocalDateTime.of(2026, 10, 4, 14, 0));
        assertThat(updatedNotification.getVersion()).isEqualTo(1L);
        assertThat(notificationRepository.findById(notSelected.getId()).orElseThrow().isRead()).isFalse();
    }

    private User persistUser(String username) {
        User user = new User();
        user.setUsername(username);
        user.setEmail(username + "@example.com");
        entityManager.persist(user);
        return user;
    }

    private Notification persistNotification(User recipient,
                                             User actor,
                                             String message,
                                             boolean read,
                                             LocalDateTime createdAt) {
        Notification notification = new Notification();
        notification.setRecipient(recipient);
        notification.setActor(actor);
        notification.setType(NotificationType.COMMENT_ADDED);
        notification.setMessage(message);
        notification.setRead(read);
        notification.setCreatedAt(createdAt);
        if (read) {
            notification.setReadAt(createdAt.plusMinutes(1));
        }
        entityManager.persist(notification);
        return notification;
    }
}
