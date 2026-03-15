package com.linkedinclone.messaging.property;

import com.linkedinclone.common.exception.BusinessException;
import com.linkedinclone.common.outbox.OutboxEventPublisher;
import com.linkedinclone.messaging.domain.model.Conversation;
import com.linkedinclone.messaging.domain.model.ConversationParticipant;
import com.linkedinclone.messaging.domain.model.Message;
import com.linkedinclone.messaging.repository.ConversationRepository;
import com.linkedinclone.messaging.repository.MessageRepository;
import com.linkedinclone.messaging.service.MessagingService;
import net.jqwik.api.*;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Property-based tests for Messaging Service using jqwik.
 *
 * Validates: Requirement R4 — solo participantes de una conversación
 * pueden acceder a sus mensajes (Propiedad 11).
 */
class MessagingPropertyTest {

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    private MessagingService buildService(ConversationRepository convRepo,
                                          MessageRepository msgRepo) {
        OutboxEventPublisher outbox = mock(OutboxEventPublisher.class);
        return new MessagingService(convRepo, msgRepo, outbox);
    }

    /**
     * Build a Conversation whose participant list contains exactly the given userIds.
     */
    private Conversation buildConversation(Long convId, List<Long> participantIds) {
        Conversation conv = new Conversation();
        conv.setId(convId);
        conv.setCreatedAt(Instant.now());
        conv.setUpdatedAt(Instant.now());

        List<ConversationParticipant> participants = new ArrayList<>();
        for (Long uid : participantIds) {
            ConversationParticipant p = ConversationParticipant.builder()
                    .conversation(conv)
                    .userId(uid)
                    .build();
            participants.add(p);
        }
        conv.setParticipants(participants);
        return conv;
    }

    // =========================================================================
    // Propiedad 11: solo participantes de conversación pueden acceder a mensajes
    //
    // Para cualquier conversación con participantes [userA, userB], un userId
    // que NO sea participante debe recibir BusinessException HTTP 403 FORBIDDEN
    // al intentar leer los mensajes.
    //
    // Validates: Requirement R4
    // =========================================================================

    @Property(tries = 100)
    @Label("Propiedad 11: no-participante siempre recibe FORBIDDEN (403) al leer mensajes")
    void nonParticipantCannotReadMessages(
            @ForAll("participantPairs") long[] participants,
            @ForAll("outsiderIds")      long outsiderId) {

        long userA = participants[0];
        long userB = participants[1];

        // Ensure outsider is genuinely not a participant
        Assume.that(outsiderId != userA && outsiderId != userB);

        long convId = 1L;
        Conversation conv = buildConversation(convId, List.of(userA, userB));

        ConversationRepository convRepo = mock(ConversationRepository.class);
        when(convRepo.findById(convId)).thenReturn(Optional.of(conv));

        MessageRepository msgRepo = mock(MessageRepository.class);
        when(msgRepo.findActiveByConversationId(eq(convId), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        MessagingService service = buildService(convRepo, msgRepo);

        // Act & Assert: outsider must be rejected with 403
        assertThatThrownBy(() -> service.getMessages(convId, outsiderId, Pageable.unpaged()))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> {
                    BusinessException be = (BusinessException) ex;
                    assertThat(be.getHttpStatus())
                            .as("Non-participant userId=%d must get FORBIDDEN", outsiderId)
                            .isEqualTo(HttpStatus.FORBIDDEN);
                    assertThat(be.getErrorCode()).isEqualTo("FORBIDDEN");
                });
    }

    @Property(tries = 100)
    @Label("Propiedad 11 (inverso): participante siempre puede leer mensajes sin excepción")
    void participantCanAlwaysReadMessages(
            @ForAll("participantPairs") long[] participants) {

        long userA = participants[0];
        long userB = participants[1];
        long convId = 1L;

        Conversation conv = buildConversation(convId, List.of(userA, userB));

        ConversationRepository convRepo = mock(ConversationRepository.class);
        when(convRepo.findById(convId)).thenReturn(Optional.of(conv));

        MessageRepository msgRepo = mock(MessageRepository.class);
        when(msgRepo.findActiveByConversationId(eq(convId), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        MessagingService service = buildService(convRepo, msgRepo);

        // Both participants must succeed without exception
        assertThat(service.getMessages(convId, userA, Pageable.unpaged())).isNotNull();
        assertThat(service.getMessages(convId, userB, Pageable.unpaged())).isNotNull();
    }

    @Property(tries = 100)
    @Label("Propiedad 11 (envío): no-participante siempre recibe FORBIDDEN (403) al enviar mensaje")
    void nonParticipantCannotSendMessage(
            @ForAll("participantPairs") long[] participants,
            @ForAll("outsiderIds")      long outsiderId,
            @ForAll("messageContents")  String content) {

        long userA = participants[0];
        long userB = participants[1];

        Assume.that(outsiderId != userA && outsiderId != userB);

        long convId = 1L;
        Conversation conv = buildConversation(convId, List.of(userA, userB));

        ConversationRepository convRepo = mock(ConversationRepository.class);
        when(convRepo.findById(convId)).thenReturn(Optional.of(conv));

        MessageRepository msgRepo = mock(MessageRepository.class);
        when(msgRepo.findByIdempotencyKey(any())).thenReturn(Optional.empty());

        MessagingService service = buildService(convRepo, msgRepo);

        assertThatThrownBy(() -> service.sendMessage(convId, outsiderId, content, null))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> {
                    BusinessException be = (BusinessException) ex;
                    assertThat(be.getHttpStatus())
                            .as("Non-participant userId=%d must get FORBIDDEN on send", outsiderId)
                            .isEqualTo(HttpStatus.FORBIDDEN);
                });
    }

    // -------------------------------------------------------------------------
    // Arbitraries
    // -------------------------------------------------------------------------

    /** Generates pairs of distinct positive user IDs [userA, userB]. */
    @Provide
    Arbitrary<long[]> participantPairs() {
        return Arbitraries.longs().between(1L, 10_000L).flatMap(userA ->
                Arbitraries.longs().between(1L, 10_000L)
                        .filter(userB -> !userB.equals(userA))
                        .map(userB -> new long[]{userA, userB})
        );
    }

    /** Generates user IDs that may or may not overlap with participants (filter applied in test). */
    @Provide
    Arbitrary<Long> outsiderIds() {
        return Arbitraries.longs().between(1L, 10_000L);
    }

    @Provide
    Arbitrary<String> messageContents() {
        return Arbitraries.strings().alpha().ofMinLength(1).ofMaxLength(200);
    }
}
