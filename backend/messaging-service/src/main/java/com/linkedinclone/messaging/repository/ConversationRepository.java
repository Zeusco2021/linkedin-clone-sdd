package com.linkedinclone.messaging.repository;

import com.linkedinclone.messaging.domain.model.Conversation;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface ConversationRepository extends JpaRepository<Conversation, Long> {

    /** Conversaciones de un usuario, ordenadas por última actividad. */
    @Query("""
        SELECT DISTINCT c FROM Conversation c
        JOIN c.participants p
        WHERE p.userId = :userId
        ORDER BY c.updatedAt DESC
    """)
    Page<Conversation> findByUserId(@Param("userId") Long userId, Pageable pageable);

    /** Busca conversación directa entre dos usuarios. */
    @Query("""
        SELECT c FROM Conversation c
        WHERE SIZE(c.participants) = 2
          AND EXISTS (SELECT p FROM c.participants p WHERE p.userId = :userA)
          AND EXISTS (SELECT p FROM c.participants p WHERE p.userId = :userB)
    """)
    Optional<Conversation> findDirectConversation(@Param("userA") Long userA, @Param("userB") Long userB);
}
