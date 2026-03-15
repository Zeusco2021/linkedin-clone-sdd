-- ============================================================
-- Media Service - Esquema de base de datos
-- ============================================================

CREATE TABLE media_assets (
    id           BIGINT        NOT NULL AUTO_INCREMENT,
    owner_id     BIGINT        NOT NULL,
    object_key   VARCHAR(512)  NOT NULL UNIQUE COMMENT 'Clave S3',
    cdn_url      VARCHAR(512),
    mime_type    VARCHAR(100),
    size_bytes   BIGINT,
    status       VARCHAR(20)   NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING|PROCESSED|QUARANTINED|DELETED',
    created_at   DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at   DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    INDEX idx_media_owner_id (owner_id),
    INDEX idx_media_status (status),
    INDEX idx_media_object_key (object_key)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
