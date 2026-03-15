package com.linkedinclone.user.service;

import com.linkedinclone.user.domain.model.UserAuditLog;
import com.linkedinclone.user.repository.UserAuditLogRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Servicio de auditoría GDPR — append-only.
 * Acciones soportadas: PROFILE_UPDATED, ACCOUNT_DELETED, DATA_EXPORTED,
 *                      CONNECTION_REQUESTED, CONNECTION_ACCEPTED
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AuditLogService {

    private final UserAuditLogRepository auditLogRepository;

    /**
     * Registra una acción sensible en el audit log.
     * Usa REQUIRES_NEW para que el log se persista incluso si la transacción
     * principal hace rollback.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void logAction(Long userId, String action, String details) {
        UserAuditLog entry = UserAuditLog.builder()
                .userId(userId)
                .action(action)
                .details(details)
                .build();
        auditLogRepository.save(entry);
        log.debug("Audit log: userId={} action={}", userId, action);
    }

    /**
     * Registra una acción con IP del cliente.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void logAction(Long userId, String action, String details, String ipAddress) {
        UserAuditLog entry = UserAuditLog.builder()
                .userId(userId)
                .action(action)
                .details(details)
                .ipAddress(ipAddress)
                .build();
        auditLogRepository.save(entry);
        log.debug("Audit log: userId={} action={} ip={}", userId, action, ipAddress);
    }
}
