package com.codeorganizer.controller;

import com.codeorganizer.dto.NotificationPageResponse;
import com.codeorganizer.dto.NotificationResponse;
import com.codeorganizer.dto.UserProfileResponse;
import com.codeorganizer.entity.NotificationType;
import com.codeorganizer.entity.User;
import com.codeorganizer.service.NotificationService;
import com.codeorganizer.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oauth2Login;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;

@WebMvcTest(NotificationController.class)
class NotificationControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private NotificationService notificationService;

    @MockitoBean
    private UserService userService;

    private User currentUser;
    private NotificationResponse notification;

    @BeforeEach
    void setUp() {
        currentUser = new User();
        currentUser.setId(1L);
        currentUser.setEmail("recipient@example.com");
        currentUser.setUsername("recipient");

        notification = new NotificationResponse(
                10L, NotificationType.COMMENT_ADDED, "New comment", "/solution/20",
                false, OffsetDateTime.of(2026, 10, 4, 12, 0, 0, 0, ZoneOffset.UTC),
                null, 2L, "actor");

        when(userService.getProfileByEmail("recipient@example.com"))
                .thenReturn(UserProfileResponse.from(currentUser));
    }

    @Test
    void getNotifications_ReturnsCurrentUsersPage() throws Exception {
        when(notificationService.getNotifications(1L, true, 0, 20))
                .thenReturn(new NotificationPageResponse(List.of(notification), 0, 20, 1, 1));

        mockMvc.perform(get("/api/notifications")
                        .param("unreadOnly", "true")
                        .with(oauth2Login().attributes(attributes ->
                                attributes.put("email", "recipient@example.com"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].id").value(10))
                .andExpect(jsonPath("$.items[0].type").value("COMMENT_ADDED"))
                .andExpect(jsonPath("$.items[0].actorUsername").value("actor"))
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    void getUnreadCount_ReturnsCount() throws Exception {
        when(notificationService.getUnreadCount(1L)).thenReturn(7L);

        mockMvc.perform(get("/api/notifications/unread-count")
                        .with(oauth2Login().attributes(attributes ->
                                attributes.put("email", "recipient@example.com"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.unreadCount").value(7));
    }

    @Test
    void markAsRead_UsesCurrentUserAndRequiresCsrf() throws Exception {
        NotificationResponse readNotification = new NotificationResponse(
                10L, NotificationType.COMMENT_ADDED, "New comment", "/solution/20",
                true, notification.createdAt(),
                OffsetDateTime.of(2026, 10, 4, 12, 1, 0, 0, ZoneOffset.UTC), 2L, "actor");
        when(notificationService.markAsRead(10L, 1L)).thenReturn(readNotification);

        mockMvc.perform(patch("/api/notifications/10/read")
                        .with(csrf())
                        .with(oauth2Login().attributes(attributes ->
                                attributes.put("email", "recipient@example.com"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.read").value(true));

        verify(notificationService).markAsRead(10L, 1L);
    }

    @Test
    void openNotification_MarksReadAndRedirectsToSolution() throws Exception {
        when(notificationService.markAsRead(10L, 1L)).thenReturn(notification);

        mockMvc.perform(post("/api/notifications/10/open")
                        .with(csrf())
                        .with(oauth2Login().attributes(attributes ->
                                attributes.put("email", "recipient@example.com"))))
                .andExpect(status().isSeeOther())
                .andExpect(redirectedUrl("/solution/20"));

        verify(notificationService).markAsRead(10L, 1L);
    }

    @Test
    void openNotification_DoesNotRedirectOutsideTheApp() throws Exception {
        NotificationResponse unsafeNotification = new NotificationResponse(
                10L, NotificationType.COMMENT_ADDED, "New comment", "//example.com",
                true, notification.createdAt(), notification.readAt(), 2L, "actor");
        when(notificationService.markAsRead(10L, 1L)).thenReturn(unsafeNotification);

        mockMvc.perform(post("/api/notifications/10/open")
                        .with(csrf())
                        .with(oauth2Login().attributes(attributes ->
                                attributes.put("email", "recipient@example.com"))))
                .andExpect(status().isSeeOther())
                .andExpect(redirectedUrl("/questions"));
    }

    @Test
    void markLoadedAsRead_ReturnsUpdatedCount() throws Exception {
        when(notificationService.markLoadedAsRead(1L, List.of(10L, 11L))).thenReturn(2);

        mockMvc.perform(patch("/api/notifications/read-all")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"notificationIds":[10,11]}
                                """)
                        .with(csrf())
                        .with(oauth2Login().attributes(attributes ->
                                attributes.put("email", "recipient@example.com"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.updatedCount").value(2));

        verify(notificationService).markLoadedAsRead(1L, List.of(10L, 11L));
    }

    @Test
    void markLoadedAsRead_RejectsEmptyIds() throws Exception {
        mockMvc.perform(patch("/api/notifications/read-all")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"notificationIds":[]}
                                """)
                        .with(csrf())
                        .with(oauth2Login().attributes(attributes ->
                                attributes.put("email", "recipient@example.com"))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void getNotifications_WithoutAuthenticationIsRejected() throws Exception {
        mockMvc.perform(get("/api/notifications"))
                .andExpect(status().is3xxRedirection());
    }
}
