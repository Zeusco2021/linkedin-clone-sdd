package com.linkedinclone.media.controller;

import com.linkedinclone.common.security.UserPrincipal;
import com.linkedinclone.media.domain.model.MediaAsset;
import com.linkedinclone.media.service.MediaService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/media")
@RequiredArgsConstructor
public class MediaController {

    private final MediaService mediaService;

    /**
     * POST /media/presigned-url
     * Genera URL pre-firmada S3 para subida directa desde el cliente.
     * Body: { "mimeType": "image/jpeg", "sizeBytes": 1048576 }
     */
    @PostMapping("/presigned-url")
    public ResponseEntity<Map<String, String>> getPresignedUrl(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestBody Map<String, Object> body) {
        Long ownerId   = Long.parseLong(principal.getUserId());
        String mimeType = (String) body.get("mimeType");
        long sizeBytes  = Long.parseLong(body.get("sizeBytes").toString());
        return ResponseEntity.ok(mediaService.generatePresignedUrl(ownerId, mimeType, sizeBytes));
    }

    /**
     * POST /media/confirm
     * Confirma que la subida fue exitosa y activa el procesamiento.
     * Body: { "mediaId": 123 }
     */
    @PostMapping("/confirm")
    public ResponseEntity<MediaAsset> confirmUpload(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestBody Map<String, Long> body) {
        Long ownerId = Long.parseLong(principal.getUserId());
        return ResponseEntity.ok(mediaService.confirmUpload(body.get("mediaId"), ownerId));
    }

    /**
     * DELETE /media/{mediaId}
     * Elimina el asset (soft delete + S3).
     */
    @DeleteMapping("/{mediaId}")
    public ResponseEntity<Void> deleteMedia(
            @PathVariable Long mediaId,
            @AuthenticationPrincipal UserPrincipal principal) {
        mediaService.deleteMedia(mediaId, Long.parseLong(principal.getUserId()));
        return ResponseEntity.noContent().build();
    }
}
