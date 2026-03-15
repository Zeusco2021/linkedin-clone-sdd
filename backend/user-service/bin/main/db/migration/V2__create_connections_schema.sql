-- ============================================================
-- User Service - Esquema de conexiones y saga
-- ============================================================

CREATE TABLE connections (
    id           BIGINT      NOT NULL AUTO_INCREMENT,
    requester_id BIGINT      NOT NULL COMMENT 'user_id del solicitante',
    addressee_id BIGINT      NOT NULL COMMENT 'user_id del destinatario',
    status       VARCHAR(20) NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING|ACCEPTED|BLOCKED',
    created_at   DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at   DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uq_connection (requester_id, addressee_id),
    INDEX idx_connections_requester (requester_id),
    INDEX idx_connections_addressee (addressee_id),
    INDEX idx_connections_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE saga_failures (
    id           BIGINT       NOT NULL AUTO_INCREMENT,
    saga_type    VARCHAR(100) NOT NULL,
    saga_id      VARCHAR(100) NOT NULL,
    step         VARCHAR(100) NOT NULL,
    payload      LONGTEXT     NOT NULL,
    error        TEXT,
    retry_count  INT          NOT NULL DEFAULT 0,
    created_at   DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    INDEX idx_saga_failures_type_id (saga_type, saga_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
