package com.linkedinclone.user.dto.response;

import lombok.Builder;
import lombok.Data;

import java.time.Instant;
import java.util.List;

/**
 * DTO para el derecho de portabilidad de datos (GDPR Art. 20).
 * Contiene todos los datos del usuario: perfil + audit log.
 */
@Data
@Builder
public class UserDataExportResponse {

    private UserProfileResponse profile;
    private List<AuditLogEntry> auditLog;
    private Instant exportedAt;

    @Data
    @Builder
    public static class AuditLogEntry {
        private Long id;
        private String action;
        private String details;
        private String ipAddress;
        private Instant createdAt;
    }
}
