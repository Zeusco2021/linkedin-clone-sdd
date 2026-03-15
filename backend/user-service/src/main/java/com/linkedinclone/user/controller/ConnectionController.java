package com.linkedinclone.user.controller;

import com.linkedinclone.user.dto.response.ConnectionResponse;
import com.linkedinclone.user.dto.response.UserProfileResponse;
import com.linkedinclone.user.service.ConnectionService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/users")
@RequiredArgsConstructor
public class ConnectionController {

    private final ConnectionService connectionService;

    /** POST /users/{userId}/connections/{targetId} — solicitar conexión */
    @PostMapping("/{userId}/connections/{targetId}")
    @PreAuthorize("#userId.toString() == authentication.principal.userId")
    public ResponseEntity<ConnectionResponse> requestConnection(
            @PathVariable Long userId,
            @PathVariable Long targetId) {
        return ResponseEntity.ok(connectionService.requestConnection(userId, targetId));
    }

    /** PUT /users/{userId}/connections/{connectionId}/accept — aceptar solicitud */
    @PutMapping("/{userId}/connections/{connectionId}/accept")
    @PreAuthorize("#userId.toString() == authentication.principal.userId")
    public ResponseEntity<ConnectionResponse> acceptConnection(
            @PathVariable Long userId,
            @PathVariable Long connectionId) {
        return ResponseEntity.ok(connectionService.acceptConnection(userId, connectionId));
    }

    /** DELETE /users/{userId}/connections/{targetId} — eliminar conexión */
    @DeleteMapping("/{userId}/connections/{targetId}")
    @PreAuthorize("#userId.toString() == authentication.principal.userId")
    public ResponseEntity<Void> removeConnection(
            @PathVariable Long userId,
            @PathVariable Long targetId) {
        connectionService.removeConnection(userId, targetId);
        return ResponseEntity.noContent().build();
    }

    /** POST /users/{userId}/block/{targetId} — bloquear usuario */
    @PostMapping("/{userId}/block/{targetId}")
    @PreAuthorize("#userId.toString() == authentication.principal.userId")
    public ResponseEntity<Void> blockUser(
            @PathVariable Long userId,
            @PathVariable Long targetId) {
        connectionService.blockUser(userId, targetId);
        return ResponseEntity.noContent().build();
    }

    /** GET /users/{userId}/connections — listar conexiones aceptadas */
    @GetMapping("/{userId}/connections")
    public ResponseEntity<Page<ConnectionResponse>> getConnections(
            @PathVariable Long userId,
            @PageableDefault(size = 20) Pageable pageable) {
        return ResponseEntity.ok(connectionService.getConnections(userId, pageable));
    }

    /** GET /users/{userId}/suggestions — sugerencias de conexión */
    @GetMapping("/{userId}/suggestions")
    public ResponseEntity<List<UserProfileResponse>> getSuggestions(
            @PathVariable Long userId,
            @RequestParam(defaultValue = "10") int limit) {
        return ResponseEntity.ok(connectionService.getSuggestions(userId, limit));
    }
}
