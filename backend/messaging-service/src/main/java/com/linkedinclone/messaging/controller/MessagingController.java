package com.linkedinclone.messaging.controller;

import com.linkedinclone.common.security.UserPrincipal;
import com.linkedinclone.messaging.domain.model.Conversation;
import com.linkedinclone.messaging.domain.model.Message;
import com.linkedinclone.messaging.service.MessagingService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/conversations")
@RequiredArgsConstructor
public class MessagingController {

    private final MessagingService messagingService;

    /** GET /conversations — listar conversaciones del usuario */
    @GetMapping
    public ResponseEntity<Page<Conversation>> getConversations(
            @AuthenticationPrincipal UserPrincipal principal,
            @PageableDefault(size = 20) Pageable pageable) {
        Long userId = Long.parseLong(principal.getUserId());
        return ResponseEntity.ok(messagingService.getConversations(userId, pageable));
    }

    /** POST /conversations — obtener o crear conversación directa */
    @PostMapping
    public ResponseEntity<Conversation> getOrCreateConversation(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestBody Map<String, Long> body) {
        Long userId  = Long.parseLong(principal.getUserId());
        Long targetId = body.get("targetUserId");
        return ResponseEntity.ok(messagingService.getOrCreateConversation(userId, targetId));
    }

    /** GET /conversations/{id}/messages — historial de mensajes */
    @GetMapping("/{id}/messages")
    public ResponseEntity<Page<Message>> getMessages(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal,
            @PageableDefault(size = 30) Pageable pageable) {
        Long userId = Long.parseLong(principal.getUserId());
        return ResponseEntity.ok(messagingService.getMessages(id, userId, pageable));
    }

    /** POST /conversations/{id}/messages — enviar mensaje */
    @PostMapping("/{id}/messages")
    public ResponseEntity<Message> sendMessage(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @RequestBody Map<String, String> body) {
        Long userId = Long.parseLong(principal.getUserId());
        Message message = messagingService.sendMessage(id, userId, body.get("content"), idempotencyKey);
        return ResponseEntity.status(HttpStatus.CREATED).body(message);
    }

    /** PUT /messages/{id}/read — marcar como leído */
    @PutMapping("/messages/{id}/read")
    public ResponseEntity<Void> markAsRead(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal) {
        messagingService.markAsRead(id, Long.parseLong(principal.getUserId()));
        return ResponseEntity.ok().build();
    }

    /** DELETE /messages/{id} — eliminar mensaje */
    @DeleteMapping("/messages/{id}")
    public ResponseEntity<Void> deleteMessage(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal) {
        messagingService.deleteMessage(id, Long.parseLong(principal.getUserId()));
        return ResponseEntity.noContent().build();
    }
}
