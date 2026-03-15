package com.linkedinclone.messaging.service;

import com.linkedinclone.common.exception.BusinessException;
import com.linkedinclone.common.exception.ResourceNotFoundException;
import com.linkedinclone.common.kafka.KafkaTopics;
import com.linkedinclone.common.outbox.OutboxEventPublisher;
import com.linkedinclone.messaging.domain.model.*;
import com.linkedinclone.messaging.repository.ConversationRepository;
import com.linkedinclone.messaging.repository.MessageRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class MessagingService {

    private final ConversationRepository conversationRepository;
    private final MessageRepository      messageRepository;
    private final OutboxEventPublisher   outboxEventPublisher;

    // -------------------------------------------------------------------------
    // Obtener o crear conversación directa
    // -------------------------------------------------------------------------

    @Transactional
    public Conversation getOrCreateConversation(Long userA, Long userB) {
        return conversationRepository.findDirectConversation(userA, userB)
                .orElseGet(() -> {
                    Conversation conv = new Conversation();
                    ConversationParticipant pA = ConversationParticipant.builder()
                            .conversation(conv).userId(userA).build();
                    ConversationParticipant pB = ConversationParticipant.builder()
                            .conversation(conv).userId(userB).build();
                    conv.setParticipants(List.of(pA, pB));
                    return conversationRepository.save(conv);
                });
    }

    // -------------------------------------------------------------------------
    // Listar conversaciones del usuario
    // -------------------------------------------------------------------------

    @Transactional(readOnly = true)
    public Page<Conversation> getConversations(Long userId, Pageable pageable) {
        return conversationRepository.findByUserId(userId, pageable);
    }

    // -------------------------------------------------------------------------
    // Obtener mensajes de una conversación (con validación de participante)
    // -------------------------------------------------------------------------

    @Transactional(readOnly = true)
    public Page<Message> getMessages(Long conversationId, Long userId, Pageable pageable) {
        Conversation conv = findConversation(conversationId);
        assertParticipant(conv, userId);
        return messageRepository.findActiveByConversationId(conversationId, pageable);
    }

    // -------------------------------------------------------------------------
    // Enviar mensaje con Idempotency-Key
    // -------------------------------------------------------------------------

    @Transactional
    public Message sendMessage(Long conversationId, Long senderId,
                               String content, String idempotencyKey) {
        // Idempotencia: si ya existe, retornar el mismo mensaje
        if (idempotencyKey != null) {
            var existing = messageRepository.findByIdempotencyKey(idempotencyKey);
            if (existing.isPresent()) {
                log.info("Mensaje duplicado detectado, retornando existente: key={}", idempotencyKey);
                return existing.get();
            }
        }

        Conversation conv = findConversation(conversationId);
        assertParticipant(conv, senderId);

        Message message = Message.builder()
                .conversation(conv)
                .senderId(senderId)
                .content(content)
                .idempotencyKey(idempotencyKey)
                .build();

        message = messageRepository.save(message);

        // Actualizar timestamp de conversación
        conv.setUpdatedAt(Instant.now());
        conversationRepository.save(conv);

        // Publicar evento con Outbox Pattern
        // Determinar el recipientId (el otro participante de la conversación)
        Long recipientId = conv.getParticipants().stream()
                .map(p -> p.getUserId())
                .filter(id -> !id.equals(senderId))
                .findFirst()
                .orElse(null);

        outboxEventPublisher.publish(
                "Message", message.getId().toString(),
                KafkaTopics.MESSAGE_SENT,
                Map.of("messageId", message.getId(),
                       "conversationId", conversationId,
                       "senderId", senderId,
                       "recipientId", recipientId != null ? recipientId : 0L,
                       "content", content.length() > 100 ? content.substring(0, 100) + "..." : content)
        );

        return message;
    }

    // -------------------------------------------------------------------------
    // Marcar mensaje como leído
    // -------------------------------------------------------------------------

    @Transactional
    public void markAsRead(Long messageId, Long userId) {
        Message message = messageRepository.findById(messageId)
                .orElseThrow(() -> new ResourceNotFoundException("Mensaje no encontrado id=" + messageId));

        assertParticipant(message.getConversation(), userId);

        if (message.getReadAt() == null && !message.getSenderId().equals(userId)) {
            message.setReadAt(Instant.now());
            messageRepository.save(message);
        }
    }

    // -------------------------------------------------------------------------
    // Eliminar mensaje (soft delete)
    // -------------------------------------------------------------------------

    @Transactional
    public void deleteMessage(Long messageId, Long userId) {
        Message message = messageRepository.findById(messageId)
                .orElseThrow(() -> new ResourceNotFoundException("Mensaje no encontrado id=" + messageId));

        if (!message.getSenderId().equals(userId)) {
            throw new BusinessException("Solo el remitente puede eliminar el mensaje",
                    "FORBIDDEN", HttpStatus.FORBIDDEN);
        }

        message.setDeletedAt(Instant.now());
        messageRepository.save(message);
    }

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    private Conversation findConversation(Long id) {
        return conversationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Conversación no encontrada id=" + id));
    }

    private void assertParticipant(Conversation conv, Long userId) {
        if (!conv.hasParticipant(userId)) {
            throw new BusinessException("No eres participante de esta conversación",
                    "FORBIDDEN", HttpStatus.FORBIDDEN);
        }
    }
}
