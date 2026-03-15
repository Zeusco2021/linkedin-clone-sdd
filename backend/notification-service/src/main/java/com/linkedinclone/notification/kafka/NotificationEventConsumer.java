package com.linkedinclone.notification.kafka;

import com.linkedinclone.common.kafka.KafkaTopics;
import com.linkedinclone.notification.domain.model.Notification.Type;
import com.linkedinclone.notification.service.NotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * Consume eventos de todos los servicios y crea notificaciones.
 * Respeta las preferencias del usuario antes de persistir.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class NotificationEventConsumer {

    private final NotificationService notificationService;

    @KafkaListener(topics = KafkaTopics.USER_CONNECTION_REQUESTED, groupId = "notification-service")
    public void onConnectionRequested(ConsumerRecord<String, Map<String, Object>> record, Acknowledgment ack) {
        try {
            Map<String, Object> p = record.value();
            Long addresseeId = toLong(p.get("addresseeId"));
            Long requesterId = toLong(p.get("requesterId"));
            Long connectionId = toLong(p.get("connectionId"));
            notificationService.createNotification(addresseeId, Type.CONNECTION_REQUEST,
                    requesterId, connectionId, "CONNECTION",
                    "Tienes una nueva solicitud de conexión");
            ack.acknowledge();
        } catch (Exception e) {
            log.error("Error procesando user.connection.requested: {}", e.getMessage(), e);
            throw e;
        }
    }

    @KafkaListener(topics = KafkaTopics.USER_CONNECTION_ACCEPTED, groupId = "notification-service")
    public void onConnectionAccepted(ConsumerRecord<String, Map<String, Object>> record, Acknowledgment ack) {
        try {
            Map<String, Object> p = record.value();
            Long requesterId = toLong(p.get("requesterId"));
            Long addresseeId = toLong(p.get("addresseeId"));
            Long connectionId = toLong(p.get("connectionId"));
            notificationService.createNotification(requesterId, Type.CONNECTION_ACCEPTED,
                    addresseeId, connectionId, "CONNECTION",
                    "Tu solicitud de conexión fue aceptada");
            ack.acknowledge();
        } catch (Exception e) {
            log.error("Error procesando user.connection.accepted: {}", e.getMessage(), e);
            throw e;
        }
    }

    @KafkaListener(topics = KafkaTopics.POST_REACTION_ADDED, groupId = "notification-service")
    public void onPostReaction(ConsumerRecord<String, Map<String, Object>> record, Acknowledgment ack) {
        try {
            Map<String, Object> p = record.value();
            Long postId  = toLong(p.get("postId"));
            Long actorId = toLong(p.get("userId"));
            Long authorId = toLong(p.get("authorId"));
            if (authorId != null && !authorId.equals(actorId)) {
                String reactionType = p.getOrDefault("type", "LIKE").toString();
                notificationService.createNotification(authorId, Type.POST_REACTION,
                        actorId, postId, "POST",
                        "Alguien reaccionó a tu publicación con " + reactionType);
            }
            ack.acknowledge();
        } catch (Exception e) {
            log.error("Error procesando post.reaction.added: {}", e.getMessage(), e);
            throw e;
        }
    }

    @KafkaListener(topics = KafkaTopics.POST_COMMENT_ADDED, groupId = "notification-service")
    public void onPostComment(ConsumerRecord<String, Map<String, Object>> record, Acknowledgment ack) {
        try {
            Map<String, Object> p = record.value();
            Long postId    = toLong(p.get("postId"));
            Long commentId = toLong(p.get("commentId"));
            Long actorId   = toLong(p.get("authorId"));
            Long postAuthorId = toLong(p.get("postAuthorId"));
            if (postAuthorId != null && !postAuthorId.equals(actorId)) {
                notificationService.createNotification(postAuthorId, Type.POST_COMMENT,
                        actorId, commentId, "POST",
                        "Alguien comentó en tu publicación");
            }
            ack.acknowledge();
        } catch (Exception e) {
            log.error("Error procesando post.comment.added: {}", e.getMessage(), e);
            throw e;
        }
    }

    @KafkaListener(topics = KafkaTopics.MESSAGE_SENT, groupId = "notification-service")
    public void onMessageSent(ConsumerRecord<String, Map<String, Object>> record, Acknowledgment ack) {
        try {
            Map<String, Object> p = record.value();
            Long messageId       = toLong(p.get("messageId"));
            Long senderId        = toLong(p.get("senderId"));
            Long recipientId     = toLong(p.get("recipientId"));
            Long conversationId  = toLong(p.get("conversationId"));
            if (recipientId != null && !recipientId.equals(senderId)) {
                notificationService.createNotification(recipientId, Type.MESSAGE_RECEIVED,
                        senderId, messageId, "MESSAGE",
                        "Tienes un nuevo mensaje");
            } else {
                log.debug("message.sent: recipientId no disponible en payload, conversationId={}", conversationId);
            }
            ack.acknowledge();
        } catch (Exception e) {
            log.error("Error procesando message.sent: {}", e.getMessage(), e);
            throw e;
        }
    }

    @KafkaListener(topics = KafkaTopics.JOB_APPLICATION_SUBMITTED, groupId = "notification-service")
    public void onJobApplication(ConsumerRecord<String, Map<String, Object>> record, Acknowledgment ack) {
        try {
            Map<String, Object> p = record.value();
            Long applicationId = toLong(p.get("applicationId"));
            Long jobId         = toLong(p.get("jobId"));
            Long applicantId   = toLong(p.get("applicantId"));
            Long recruiterId   = toLong(p.get("recruiterId"));
            if (recruiterId != null) {
                notificationService.createNotification(recruiterId, Type.JOB_APPLICATION,
                        applicantId, applicationId, "JOB",
                        "Alguien aplicó a tu oferta de empleo");
            } else {
                log.debug("job.application.submitted: recruiterId no disponible en payload, jobId={}", jobId);
            }
            ack.acknowledge();
        } catch (Exception e) {
            log.error("Error procesando job.application.submitted: {}", e.getMessage(), e);
            throw e;
        }
    }

    @KafkaListener(topics = KafkaTopics.JOB_CREATED, groupId = "notification-service")
    public void onJobCreated(ConsumerRecord<String, Map<String, Object>> record, Acknowledgment ack) {
        // job.created is consumed for future job-alert notifications.
        // Currently logs the event; job alert model will be added in a future iteration.
        Map<String, Object> p = record.value();
        log.info("Nuevo empleo publicado: jobId={}, title={}, companyId={}",
                p.get("jobId"), p.get("title"), p.get("companyId"));
        ack.acknowledge();
    }

    // -------------------------------------------------------------------------
    // Helper
    // -------------------------------------------------------------------------

    private Long toLong(Object value) {
        if (value == null) return null;
        if (value instanceof Number) return ((Number) value).longValue();
        try {
            return Long.valueOf(value.toString());
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
