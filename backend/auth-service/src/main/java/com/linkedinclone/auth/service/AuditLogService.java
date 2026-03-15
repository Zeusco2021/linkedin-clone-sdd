package com.linkedinclone.auth.service;

import com.linkedinclone.auth.domain.model.AuditLog;
import com.linkedinclone.auth.domain.model.AuditLog.AuditAction;
import com.linkedinclone.auth.repository.AuditLogRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuditLogService {

    private final AuditLogRepository auditLogRepository;

    public void log(Long userId, AuditAction action, String ipAddress, String userAgent) {
        AuditLog entry = AuditLog.builder()
                .userId(userId)
                .action(action)
                .ipAddress(ipAddress)
                .userAgent(userAgent)
                .build();
        auditLogRepository.save(entry);
        log.debug("Audit log saved: userId={}, action={}", userId, action);
    }
}
