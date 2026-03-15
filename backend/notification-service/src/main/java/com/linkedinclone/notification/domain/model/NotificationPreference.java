package com.linkedinclone.notification.domain.model;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "notification_preferences")
@Getter @Setter @Builder
@NoArgsConstructor @AllArgsConstructor
public class NotificationPreference {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false, unique = true)
    private Long userId;

    @Column(name = "connection_requests", nullable = false)
    @Builder.Default private boolean connectionRequests = true;

    @Column(name = "connection_accepted", nullable = false)
    @Builder.Default private boolean connectionAccepted = true;

    @Column(name = "post_reactions", nullable = false)
    @Builder.Default private boolean postReactions = true;

    @Column(name = "post_comments", nullable = false)
    @Builder.Default private boolean postComments = true;

    @Column(name = "messages", nullable = false)
    @Builder.Default private boolean messages = true;

    @Column(name = "job_applications", nullable = false)
    @Builder.Default private boolean jobApplications = true;

    /** Verifica si el tipo de notificación está habilitado para el usuario. */
    public boolean isEnabled(Notification.Type type) {
        return switch (type) {
            case CONNECTION_REQUEST  -> connectionRequests;
            case CONNECTION_ACCEPTED -> connectionAccepted;
            case POST_REACTION       -> postReactions;
            case POST_COMMENT        -> postComments;
            case MESSAGE_RECEIVED    -> messages;
            case JOB_APPLICATION     -> jobApplications;
        };
    }
}
