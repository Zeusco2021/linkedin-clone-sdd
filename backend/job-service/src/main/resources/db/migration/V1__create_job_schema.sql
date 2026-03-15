-- ============================================================
-- Job Service - Esquema de base de datos
-- ============================================================

CREATE TABLE jobs (
    id           BIGINT        NOT NULL AUTO_INCREMENT,
    company_id   BIGINT        NOT NULL,
    poster_id    BIGINT        NOT NULL COMMENT 'user_id del reclutador',
    title        VARCHAR(255)  NOT NULL,
    description  TEXT          NOT NULL,
    location     VARCHAR(255),
    is_remote    BOOLEAN       NOT NULL DEFAULT FALSE,
    job_type     VARCHAR(50)   NOT NULL DEFAULT 'FULL_TIME' COMMENT 'FULL_TIME|PART_TIME|CONTRACT|INTERNSHIP',
    salary_min   DECIMAL(12,2),
    salary_max   DECIMAL(12,2),
    currency     VARCHAR(10)   DEFAULT 'USD',
    status       VARCHAR(20)   NOT NULL DEFAULT 'ACTIVE' COMMENT 'ACTIVE|CLOSED|DRAFT',
    created_at   DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at   DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    INDEX idx_jobs_company_id (company_id),
    INDEX idx_jobs_status (status),
    INDEX idx_jobs_created_at (created_at DESC),
    FULLTEXT INDEX ft_jobs_title_desc (title, description)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE job_required_skills (
    job_id BIGINT       NOT NULL,
    skill  VARCHAR(100) NOT NULL,
    PRIMARY KEY (job_id, skill),
    CONSTRAINT fk_skills_job FOREIGN KEY (job_id) REFERENCES jobs(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE job_applications (
    id              BIGINT       NOT NULL AUTO_INCREMENT,
    job_id          BIGINT       NOT NULL,
    applicant_id    BIGINT       NOT NULL,
    cover_letter    TEXT,
    resume_url      VARCHAR(512),
    idempotency_key VARCHAR(100) UNIQUE,
    status          VARCHAR(20)  NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING|REVIEWED|REJECTED|ACCEPTED',
    applied_at      DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at      DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uq_application (job_id, applicant_id),
    INDEX idx_applications_job_id (job_id),
    INDEX idx_applications_applicant_id (applicant_id),
    CONSTRAINT fk_applications_job FOREIGN KEY (job_id) REFERENCES jobs(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE outbox_events (
    id             CHAR(36)     NOT NULL,
    aggregate_type VARCHAR(100) NOT NULL,
    aggregate_id   VARCHAR(100) NOT NULL,
    event_type     VARCHAR(255) NOT NULL,
    payload        LONGTEXT     NOT NULL,
    status         VARCHAR(20)  NOT NULL DEFAULT 'PENDING',
    retry_count    INT          NOT NULL DEFAULT 0,
    created_at     DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    processed_at   DATETIME(6),
    PRIMARY KEY (id),
    INDEX idx_outbox_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
