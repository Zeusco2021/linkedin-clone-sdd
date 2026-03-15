package com.linkedinclone.notification.controller;

import com.linkedinclone.common.security.UserPrincipal;
import com.linkedinclone.notification.domain.model.Notification;
import com.linkedinclone.notification.domain.model.NotificationPreference;
import com.linkedinclone.notification.service.NotificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/notifications")
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationService notificationService;

    /** GET /notifications — listar notificaciones */
    @GetMapping
    public ResponseEntity<Page<Notification>> getNotifications(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(defaultValue = "false") boolean unreadOnly,
            @PageableDefault(size = 20) Pageable pageable) {
        Long userId = Long.parseLong(principal.getUserId());
        return ResponseEntity.ok(notificationService.getNotifications(userId, unreadOnly, pageable));
    }

    /** GET /notifications/unread-count — conteo de no leídas */
    @GetMapping("/unread-count")
    public ResponseEntity<Map<String, Long>> getUnreadCount(
            @AuthenticationPrincipal UserPrincipal principal) {
        long count = notificationService.countUnread(Long.parseLong(principal.getUserId()));
        return ResponseEntity.ok(Map.of("count", count));
    }

    /** PUT /notifications/{id}/read — marcar como leída */
    @PutMapping("/{id}/read")
    public ResponseEntity<Void> markAsRead(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal) {
        notificationService.markAsRead(id, Long.parseLong(principal.getUserId()));
        return ResponseEntity.ok().build();
    }

    /** PUT /notifications/read-all — marcar todas como leídas */
    @PutMapping("/read-all")
    public ResponseEntity<Map<String, Integer>> markAllAsRead(
            @AuthenticationPrincipal UserPrincipal principal) {
        int count = notificationService.markAllAsRead(Long.parseLong(principal.getUserId()));
        return ResponseEntity.ok(Map.of("updated", count));
    }

    /** GET /notifications/preferences — obtener preferencias */
    @GetMapping("/preferences")
    public ResponseEntity<NotificationPreference> getPreferences(
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(notificationService.getPreferences(Long.parseLong(principal.getUserId())));
    }

    /** PUT /notifications/preferences — actualizar preferencias */
    @PutMapping("/preferences")
    public ResponseEntity<NotificationPreference> updatePreferences(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestBody NotificationPreference prefs) {
        return ResponseEntity.ok(notificationService.updatePreferences(
                Long.parseLong(principal.getUserId()), prefs));
    }
}
