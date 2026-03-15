package com.linkedinclone.user.domain.model;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

/**
 * Registro inmutable de auditoría GDPR.
 * No tiene @PreUpdate — una vez creado no se modifica.
 */
@Entity
@Table(name = "user_audit_log")
@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserAuditLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(nullable = false, length = 100)
    private String action;

    @Column(columnDefinition = "TEXT")
    private String details;

    @Column(name = "ip_address", length = 45)
    private String ipAddress;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @PrePersist
    void prePersist() {
        this.createdAt = Instant.now();
    }
}
