-- ============================================================
-- GDPR Compliance — V3
-- ============================================================

-- 1. Tabla de audit log inmutable (sin UPDATE/DELETE en aplicación)
CREATE TABLE user_audit_log (
    id         BIGINT       NOT NULL AUTO_INCREMENT,
    user_id    BIGINT       NOT NULL,
    action     VARCHAR(100) NOT NULL,
    details    TEXT,
    ip_address VARCHAR(45),
    created_at DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    INDEX idx_audit_log_user_id (user_id),
    INDEX idx_audit_log_created_at (created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
  COMMENT='Append-only audit log. No UPDATE/DELETE permissions granted to app user.';

-- 2. Columna deleted_at para retención GDPR (purga a los 30 días)
ALTER TABLE user_profiles
    ADD COLUMN deleted_at DATETIME(6) NULL DEFAULT NULL
        COMMENT 'Timestamp del soft delete. Purga permanente tras 30 días.';

-- 3. Índice compuesto para consultas eficientes del DataRetentionScheduler
CREATE INDEX idx_user_profiles_deleted_retention
    ON user_profiles (is_deleted, deleted_at);
