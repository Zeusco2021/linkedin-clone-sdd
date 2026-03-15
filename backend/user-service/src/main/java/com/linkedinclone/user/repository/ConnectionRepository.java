package com.linkedinclone.user.repository;

import com.linkedinclone.user.domain.model.Connection;
import com.linkedinclone.user.domain.model.Connection.Status;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ConnectionRepository extends JpaRepository<Connection, Long> {

    /** Busca conexión en cualquier dirección entre dos usuarios. */
    @Query("""
        SELECT c FROM Connection c
        WHERE (c.requesterId = :a AND c.addresseeId = :b)
           OR (c.requesterId = :b AND c.addresseeId = :a)
    """)
    Optional<Connection> findBetween(@Param("a") Long a, @Param("b") Long b);

    /** Conexiones aceptadas de un usuario (en cualquier dirección). */
    @Query("""
        SELECT c FROM Connection c
        WHERE (c.requesterId = :userId OR c.addresseeId = :userId)
          AND c.status = 'ACCEPTED'
    """)
    Page<Connection> findAcceptedByUserId(@Param("userId") Long userId, Pageable pageable);

    /** IDs de conexiones aceptadas (para algoritmo de sugerencias). */
    @Query("""
        SELECT CASE WHEN c.requesterId = :userId THEN c.addresseeId ELSE c.requesterId END
        FROM Connection c
        WHERE (c.requesterId = :userId OR c.addresseeId = :userId)
          AND c.status = 'ACCEPTED'
    """)
    List<Long> findAcceptedConnectionIds(@Param("userId") Long userId);

    /** IDs de usuarios bloqueados por el usuario. */
    @Query("""
        SELECT c.addresseeId FROM Connection c
        WHERE c.requesterId = :userId AND c.status = 'BLOCKED'
    """)
    List<Long> findBlockedByUser(@Param("userId") Long userId);

    /** Solicitudes pendientes recibidas. */
    @Query("""
        SELECT c FROM Connection c
        WHERE c.addresseeId = :userId AND c.status = 'PENDING'
    """)
    Page<Connection> findPendingReceived(@Param("userId") Long userId, Pageable pageable);
}
