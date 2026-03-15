package com.linkedinclone.messaging.repository;

import com.linkedinclone.messaging.domain.model.Message;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface MessageRepository extends JpaRepository<Message, Long> {

    @Query("SELECT m FROM Message m WHERE m.conversation.id = :convId AND m.deletedAt IS NULL ORDER BY m.createdAt DESC")
    Page<Message> findActiveByConversationId(@Param("convId") Long convId, Pageable pageable);

    Optional<Message> findByIdempotencyKey(String idempotencyKey);

    long countByConversationIdAndReadAtIsNullAndSenderIdNot(Long conversationId, Long userId);
}
