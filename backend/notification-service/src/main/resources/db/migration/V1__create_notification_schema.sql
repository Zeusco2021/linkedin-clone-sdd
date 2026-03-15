-- ============================================================
-- Notification Service - Esquema de base de datos
-- ============================================================

CREATE TABLE notifications (
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    user_id     BIGINT       NOT NULL COMMENT 'Destinatario',
    type        VARCHAR(50)  NOT NULL COMMENT 'CONNECTION_REQUEST|CONNECTION_ACCEPTED|POST_REACTION|POST_COMMENT|MESSAGE_RECEIVED|JOB_APPLICATION',
    actor_id    BIGINT       COMMENT 'Usuario que generó la notificación',
    entity_id   BIGINT       COMMENT 'ID del recurso relacionado (post, mensaje, etc.)',
    entity_type VARCHAR(50)  COMMENT 'POST|MESSAGE|JOB|CONNECTION',
    message     VARCHAR(500) NOT NULL,
    is_read     BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at  DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    INDEX idx_notifications_user_id (user_id),
    INDEX idx_notifications_is_read (user_id, is_read),
    INDEX idx_notifications_created_at (created_at DESC)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE notification_preferences (
    id                      BIGINT  NOT NULL AUTO_INCREMENT,
    user_id                 BIGINT  NOT NULL UNIQUE,
    connection_requests     BOOLEAN NOT NULL DEFAULT TRUE,
    connection_accepted     BOOLEAN NOT NULL DEFAULT TRUE,
    post_reactions          BOOLEAN NOT NULL DEFAULT TRUE,
    post_comments           BOOLEAN NOT NULL DEFAULT TRUE,
    messages                BOOLEAN NOT NULL DEFAULT TRUE,
    job_applications        BOOLEAN NOT NULL DEFAULT TRUE,
    PRIMARY KEY (id),
    INDEX idx_prefs_user_id (user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
