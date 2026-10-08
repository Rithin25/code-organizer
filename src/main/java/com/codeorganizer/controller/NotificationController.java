package com.codeorganizer.controller;

import com.codeorganizer.dto.MarkNotificationsReadRequest;
import com.codeorganizer.dto.MarkNotificationsReadResponse;
import com.codeorganizer.dto.NotificationPageResponse;
import com.codeorganizer.dto.NotificationResponse;
import com.codeorganizer.dto.UnreadNotificationCountResponse;
import com.codeorganizer.dto.UserProfileResponse;
import com.codeorganizer.service.NotificationService;
import com.codeorganizer.service.UserService;
import jakarta.validation.Valid;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;

@RestController
@RequestMapping("/api/notifications")
public class NotificationController {

    private final NotificationService notificationService;
    private final UserService userService;

    public NotificationController(NotificationService notificationService,
                                  UserService userService) {
        this.notificationService = notificationService;
        this.userService = userService;
    }

    @GetMapping
    public NotificationPageResponse getNotifications(
            @RequestParam(defaultValue = "false") boolean unreadOnly,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            OAuth2AuthenticationToken token) {
        UserProfileResponse currentUser = currentUser(token);
        return notificationService.getNotifications(currentUser.id(), unreadOnly, page, size);
    }

    @GetMapping("/unread-count")
    public UnreadNotificationCountResponse getUnreadCount(OAuth2AuthenticationToken token) {
        UserProfileResponse currentUser = currentUser(token);
        return new UnreadNotificationCountResponse(notificationService.getUnreadCount(currentUser.id()));
    }

    @PatchMapping("/{notificationId}/read")
    public NotificationResponse markAsRead(@PathVariable Long notificationId,
                                           OAuth2AuthenticationToken token) {
        UserProfileResponse currentUser = currentUser(token);
        return notificationService.markAsRead(notificationId, currentUser.id());
    }

    @PostMapping("/{notificationId}/open")
    public ResponseEntity<Void> openNotification(@PathVariable Long notificationId,
                                                 OAuth2AuthenticationToken token) {
        UserProfileResponse currentUser = currentUser(token);
        NotificationResponse notification = notificationService.markAsRead(notificationId, currentUser.id());
        String target = notification.targetUrl();
        if (target == null || !target.matches("/solution/[0-9]+")) {
            target = "/questions";
        }
        return ResponseEntity.status(HttpStatus.SEE_OTHER).location(URI.create(target)).build();
    }

    @PatchMapping("/read-all")
    public MarkNotificationsReadResponse markLoadedAsRead(
            @Valid @RequestBody MarkNotificationsReadRequest request,
            OAuth2AuthenticationToken token) {
        UserProfileResponse currentUser = currentUser(token);
        return new MarkNotificationsReadResponse(
                notificationService.markLoadedAsRead(currentUser.id(), request.notificationIds()));
    }

    private UserProfileResponse currentUser(OAuth2AuthenticationToken token) {
        String email = token.getPrincipal().getAttribute("email");
        return userService.getProfileByEmail(email);
    }
}
