package com.campusbook.controller;

import com.campusbook.dto.NotificationDtos.NotificationResponse;
import com.campusbook.dto.NotificationDtos.UnreadCountResponse;
import com.campusbook.model.User;
import com.campusbook.service.AuthService;
import com.campusbook.service.NotificationService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/** In-app messages. Every endpoint is scoped to the caller's own inbox. */
@RestController
@RequestMapping("/api/notifications")
public class NotificationController {

    private final NotificationService notificationService;
    private final AuthService authService;

    public NotificationController(NotificationService notificationService, AuthService authService) {
        this.notificationService = notificationService;
        this.authService = authService;
    }

    /** 31. GET /api/notifications - your inbox, newest first. */
    @GetMapping
    public ResponseEntity<List<NotificationResponse>> list() {
        User me = authService.currentUser();
        return ResponseEntity.ok(notificationService.listFor(me.getId())
                .stream().map(NotificationResponse::from).toList());
    }

    /** 32. GET /api/notifications/unread - only what you haven't opened. */
    @GetMapping("/unread")
    public ResponseEntity<List<NotificationResponse>> unread() {
        User me = authService.currentUser();
        return ResponseEntity.ok(notificationService.listUnreadFor(me.getId())
                .stream().map(NotificationResponse::from).toList());
    }

    /** 33. GET /api/notifications/count - the number for the bell badge. */
    @GetMapping("/count")
    public ResponseEntity<UnreadCountResponse> count() {
        User me = authService.currentUser();
        return ResponseEntity.ok(new UnreadCountResponse(notificationService.unreadCount(me.getId())));
    }

    /** 34. PUT /api/notifications/{id}/read - mark one as read. */
    @PutMapping("/{id}/read")
    public ResponseEntity<NotificationResponse> markRead(@PathVariable Long id) {
        User me = authService.currentUser();
        return ResponseEntity.ok(NotificationResponse.from(notificationService.markRead(id, me.getId())));
    }

    /** 35. PUT /api/notifications/read-all - mark the whole inbox as read. */
    @PutMapping("/read-all")
    public ResponseEntity<Map<String, Integer>> markAllRead() {
        User me = authService.currentUser();
        return ResponseEntity.ok(Map.of("marked", notificationService.markAllRead(me.getId())));
    }

    /** 36. DELETE /api/notifications/{id} - remove one message. */
    @DeleteMapping("/{id}")
    public ResponseEntity<Map<String, String>> delete(@PathVariable Long id) {
        User me = authService.currentUser();
        notificationService.delete(id, me.getId());
        return ResponseEntity.ok(Map.of("message", "Notification removed"));
    }

    /** 37. DELETE /api/notifications - empty your inbox. */
    @DeleteMapping
    public ResponseEntity<Map<String, String>> clearAll() {
        User me = authService.currentUser();
        notificationService.clearAll(me.getId());
        return ResponseEntity.ok(Map.of("message", "Inbox cleared"));
    }
}
