package com.linkedinclone.notification.service;

import com.linkedinclone.notification.domain.model.Notification;
import com.linkedinclone.notification.domain.model.NotificationPreference;
import com.linkedinclone.notification.repository.NotificationPreferenceRepository;
import com.linkedinclone.notification.repository.NotificationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationService {

    private final NotificationRepository           notificationRepository;
    private final NotificationPreferenceRepository preferenceRepository;

    @Transactional
    public Notification createNotification(Long userId, Notification.Type type,
                                           Long actorId, Long entityId,
                                           String entityType, String message) {
        // Respetar preferencias del usuario
        NotificationPreference prefs = preferenceRepository.findByUserId(userId)
                .orElseGet(() -> NotificationPreference.builder().userId(userId).build());

        if (!prefs.isEnabled(type)) {
            log.debug("Notificación tipo={} deshabilitada para userId={}", type, userId);
            return null;
        }

        Notification notification = Notification.builder()
                .userId(userId).type(type).actorId(actorId)
                .entityId(entityId).entityType(entityType).message(message)
                .build();

        return notificationRepository.save(notification);
    }

    @Transactional(readOnly = true)
    public Page<Notification> getNotifications(Long userId, boolean unreadOnly, Pageable pageable) {
        return unreadOnly
                ? notificationRepository.findByUserIdAndReadFalseOrderByCreatedAtDesc(userId, pageable)
                : notificationRepository.findByUserIdOrderByCreatedAtDesc(userId, pageable);
    }

    @Transactional(readOnly = true)
    public long countUnread(Long userId) {
        return notificationRepository.countByUserIdAndReadFalse(userId);
    }

    @Transactional
    public void markAsRead(Long notificationId, Long userId) {
        notificationRepository.findById(notificationId).ifPresent(n -> {
            if (n.getUserId().equals(userId)) {
                n.setRead(true);
                notificationRepository.save(n);
            }
        });
    }

    @Transactional
    public int markAllAsRead(Long userId) {
        return notificationRepository.markAllAsRead(userId);
    }

    @Transactional
    public NotificationPreference updatePreferences(Long userId, NotificationPreference prefs) {
        NotificationPreference existing = preferenceRepository.findByUserId(userId)
                .orElseGet(() -> NotificationPreference.builder().userId(userId).build());
        existing.setConnectionRequests(prefs.isConnectionRequests());
        existing.setConnectionAccepted(prefs.isConnectionAccepted());
        existing.setPostReactions(prefs.isPostReactions());
        existing.setPostComments(prefs.isPostComments());
        existing.setMessages(prefs.isMessages());
        existing.setJobApplications(prefs.isJobApplications());
        return preferenceRepository.save(existing);
    }

    @Transactional(readOnly = true)
    public NotificationPreference getPreferences(Long userId) {
        return preferenceRepository.findByUserId(userId)
                .orElseGet(() -> NotificationPreference.builder().userId(userId).build());
    }
}
