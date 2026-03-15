package com.linkedinclone.user.controller;

import com.linkedinclone.user.dto.request.ExperienceRequest;
import com.linkedinclone.user.dto.request.UpdateProfileRequest;
import com.linkedinclone.user.dto.request.UpdateSkillsRequest;
import com.linkedinclone.user.dto.response.UserDataExportResponse;
import com.linkedinclone.user.dto.response.UserProfileResponse;
import com.linkedinclone.user.service.AuditLogService;
import com.linkedinclone.user.service.UserCommandService;
import com.linkedinclone.user.service.UserQueryService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;

@RestController
@RequestMapping("/users")
@RequiredArgsConstructor
public class UserController {

    private final UserQueryService   queryService;
    private final UserCommandService commandService;
    private final AuditLogService    auditLogService;
    private final com.linkedinclone.user.repository.UserAuditLogRepository auditLogRepository;

    /** GET /users/{userId} — obtener perfil (con caché Redis) */
    @GetMapping("/{userId}")
    public ResponseEntity<UserProfileResponse> getProfile(@PathVariable Long userId) {
        return ResponseEntity.ok(queryService.getProfile(userId));
    }

    /** PUT /users/{userId} — actualizar perfil (solo el propio usuario) */
    @PutMapping("/{userId}")
    @PreAuthorize("#userId.toString() == authentication.principal.userId")
    public ResponseEntity<UserProfileResponse> updateProfile(
            @PathVariable Long userId,
            @Valid @RequestBody UpdateProfileRequest request) {
        return ResponseEntity.ok(commandService.updateProfile(userId, request));
    }

    /** PUT /users/{userId}/skills — reemplazar lista de habilidades */
    @PutMapping("/{userId}/skills")
    @PreAuthorize("#userId.toString() == authentication.principal.userId")
    public ResponseEntity<UserProfileResponse> updateSkills(
            @PathVariable Long userId,
            @Valid @RequestBody UpdateSkillsRequest request) {
        return ResponseEntity.ok(commandService.updateSkills(userId, request));
    }

    /** POST /users/{userId}/experience — agregar experiencia laboral */
    @PostMapping("/{userId}/experience")
    @PreAuthorize("#userId.toString() == authentication.principal.userId")
    public ResponseEntity<UserProfileResponse> addExperience(
            @PathVariable Long userId,
            @Valid @RequestBody ExperienceRequest request) {
        return ResponseEntity.ok(commandService.addExperience(userId, request));
    }

    /** DELETE /users/{userId} — eliminar cuenta (soft delete) */
    @DeleteMapping("/{userId}")
    @PreAuthorize("#userId.toString() == authentication.principal.userId")
    public ResponseEntity<Void> deleteProfile(@PathVariable Long userId) {
        commandService.deleteProfile(userId);
        return ResponseEntity.noContent().build();
    }

    /**
     * GET /users/{userId}/data-export — derecho de portabilidad GDPR (Art. 20).
     * Solo el propio usuario puede exportar sus datos.
     */
    @GetMapping("/{userId}/data-export")
    @PreAuthorize("#userId.toString() == authentication.principal.userId")
    public ResponseEntity<UserDataExportResponse> exportData(@PathVariable Long userId) {
        UserProfileResponse profile = queryService.getProfile(userId);

        List<UserDataExportResponse.AuditLogEntry> auditEntries = auditLogRepository
                .findByUserId(userId)
                .stream()
                .map(e -> UserDataExportResponse.AuditLogEntry.builder()
                        .id(e.getId())
                        .action(e.getAction())
                        .details(e.getDetails())
                        .ipAddress(e.getIpAddress())
                        .createdAt(e.getCreatedAt())
                        .build())
                .toList();

        auditLogService.logAction(userId, "DATA_EXPORTED", "User requested data export");

        UserDataExportResponse response = UserDataExportResponse.builder()
                .profile(profile)
                .auditLog(auditEntries)
                .exportedAt(Instant.now())
                .build();

        return ResponseEntity.ok(response);
    }
}
