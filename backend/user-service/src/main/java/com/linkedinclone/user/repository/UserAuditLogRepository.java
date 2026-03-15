package com.linkedinclone.user.repository;

import com.linkedinclone.user.domain.model.UserAuditLog;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/**
 * Repositorio append-only para el audit log.
 * No expone métodos de update ni delete — el log es inmutable.
 */
public interface UserAuditLogRepository extends JpaRepository<UserAuditLog, Long> {

    List<UserAuditLog> findByUserId(Long userId);
}
