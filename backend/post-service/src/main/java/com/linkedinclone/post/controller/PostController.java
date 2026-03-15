package com.linkedinclone.post.controller;

import com.linkedinclone.common.security.UserPrincipal;
import com.linkedinclone.post.dto.request.AddReactionRequest;
import com.linkedinclone.post.dto.request.CreatePostRequest;
import com.linkedinclone.post.dto.response.PostResponse;
import com.linkedinclone.post.service.PostCommandService;
import com.linkedinclone.post.service.PostQueryService;
import jakarta.validation.Valid;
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
@RequestMapping("/posts")
@RequiredArgsConstructor
public class PostController {

    private final PostCommandService commandService;
    private final PostQueryService   queryService;

    /** POST /posts — crear post con Idempotency-Key */
    @PostMapping
    public ResponseEntity<PostResponse> createPost(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody CreatePostRequest request) {
        var post = commandService.createPost(Long.parseLong(principal.getUserId()), request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(queryService.getPost(post.getId()));
    }

    /** GET /posts/{postId} — obtener post (con caché) */
    @GetMapping("/{postId}")
    public ResponseEntity<PostResponse> getPost(@PathVariable Long postId) {
        return ResponseEntity.ok(queryService.getPost(postId));
    }

    /** PUT /posts/{postId} — actualizar contenido */
    @PutMapping("/{postId}")
    public ResponseEntity<PostResponse> updatePost(
            @PathVariable Long postId,
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestBody Map<String, String> body) {
        var post = commandService.updatePost(postId, Long.parseLong(principal.getUserId()), body.get("content"));
        return ResponseEntity.ok(queryService.getPost(post.getId()));
    }

    /** DELETE /posts/{postId} — soft delete */
    @DeleteMapping("/{postId}")
    public ResponseEntity<Void> deletePost(
            @PathVariable Long postId,
            @AuthenticationPrincipal UserPrincipal principal) {
        commandService.deletePost(postId, Long.parseLong(principal.getUserId()));
        return ResponseEntity.noContent().build();
    }

    /** POST /posts/{postId}/reactions — upsert reacción */
    @PostMapping("/{postId}/reactions")
    public ResponseEntity<Void> addReaction(
            @PathVariable Long postId,
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody AddReactionRequest request) {
        commandService.upsertReaction(postId, Long.parseLong(principal.getUserId()), request);
        return ResponseEntity.ok().build();
    }

    /** POST /posts/{postId}/comments — agregar comentario */
    @PostMapping("/{postId}/comments")
    public ResponseEntity<Void> addComment(
            @PathVariable Long postId,
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestBody Map<String, Object> body) {
        Long parentId = body.get("parentId") != null
                ? Long.parseLong(body.get("parentId").toString()) : null;
        commandService.addComment(postId, Long.parseLong(principal.getUserId()),
                (String) body.get("content"), parentId);
        return ResponseEntity.status(HttpStatus.CREATED).build();
    }

    /** GET /posts/trending — posts más populares en 24h */
    @GetMapping("/trending")
    public ResponseEntity<Page<PostResponse>> getTrending(
            @PageableDefault(size = 20) Pageable pageable) {
        return ResponseEntity.ok(queryService.getTrending(pageable));
    }
}
