package com.linkedinclone.media.service;

import com.linkedinclone.common.exception.BusinessException;
import com.linkedinclone.common.exception.ResourceNotFoundException;
import com.linkedinclone.media.domain.model.MediaAsset;
import com.linkedinclone.media.repository.MediaAssetRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.PresignedPutObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

import java.time.Duration;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class MediaService {

    private static final Set<String> ALLOWED_IMAGE_TYPES = Set.of(
            "image/jpeg", "image/png", "image/gif", "image/webp");
    private static final Set<String> ALLOWED_VIDEO_TYPES = Set.of(
            "video/mp4", "video/webm", "video/quicktime");
    private static final long MAX_IMAGE_BYTES = 10L * 1024 * 1024;  // 10 MB
    private static final long MAX_VIDEO_BYTES = 100L * 1024 * 1024; // 100 MB

    private final MediaAssetRepository mediaAssetRepository;
    private final S3Presigner           s3Presigner;

    @Value("${aws.s3.bucket}")
    private String bucket;

    @Value("${aws.cloudfront.domain:}")
    private String cloudfrontDomain;

    /**
     * Genera una URL pre-firmada S3 para subida directa desde el cliente.
     * Valida MIME type y tamaño antes de generar la URL.
     */
    @Transactional
    public Map<String, String> generatePresignedUrl(Long ownerId, String mimeType, long sizeBytes) {
        validateMedia(mimeType, sizeBytes);

        String objectKey = "media/" + ownerId + "/" + UUID.randomUUID();

        // Registrar asset en estado PENDING
        MediaAsset asset = MediaAsset.builder()
                .ownerId(ownerId)
                .objectKey(objectKey)
                .mimeType(mimeType)
                .sizeBytes(sizeBytes)
                .status(MediaAsset.Status.PENDING)
                .build();
        asset = mediaAssetRepository.save(asset);

        // Generar URL pre-firmada (15 min de expiración)
        PutObjectRequest putRequest = PutObjectRequest.builder()
                .bucket(bucket)
                .key(objectKey)
                .contentType(mimeType)
                .contentLength(sizeBytes)
                .build();

        PresignedPutObjectRequest presigned = s3Presigner.presignPutObject(r -> r
                .signatureDuration(Duration.ofMinutes(15))
                .putObjectRequest(putRequest));

        log.info("URL pre-firmada generada para mediaId={}, objectKey={}", asset.getId(), objectKey);

        return Map.of(
                "mediaId",    asset.getId().toString(),
                "uploadUrl",  presigned.url().toString(),
                "objectKey",  objectKey
        );
    }

    /**
     * Confirma que la subida fue exitosa y actualiza el estado a PROCESSED.
     */
    @Transactional
    public MediaAsset confirmUpload(Long mediaId, Long ownerId) {
        MediaAsset asset = mediaAssetRepository.findById(mediaId)
                .orElseThrow(() -> new ResourceNotFoundException("Media no encontrado id=" + mediaId));

        if (!asset.getOwnerId().equals(ownerId)) {
            throw new BusinessException("Sin permiso", "FORBIDDEN", HttpStatus.FORBIDDEN);
        }

        String cdnUrl = cloudfrontDomain.isBlank()
                ? "https://" + bucket + ".s3.amazonaws.com/" + asset.getObjectKey()
                : "https://" + cloudfrontDomain + "/" + asset.getObjectKey();

        asset.setCdnUrl(cdnUrl);
        asset.setStatus(MediaAsset.Status.PROCESSED);
        return mediaAssetRepository.save(asset);
    }

    /**
     * Marca un asset como QUARANTINED cuando GuardDuty detecta malware.
     */
    @Transactional
    public void quarantineMedia(String objectKey) {
        mediaAssetRepository.findByObjectKey(objectKey).ifPresent(asset -> {
            asset.setStatus(MediaAsset.Status.QUARANTINED);
            mediaAssetRepository.save(asset);
            log.warn("Media en cuarentena por malware: objectKey={}", objectKey);
        });
    }

    @Transactional
    public void deleteMedia(Long mediaId, Long ownerId) {
        MediaAsset asset = mediaAssetRepository.findById(mediaId)
                .orElseThrow(() -> new ResourceNotFoundException("Media no encontrado id=" + mediaId));

        if (!asset.getOwnerId().equals(ownerId)) {
            throw new BusinessException("Sin permiso", "FORBIDDEN", HttpStatus.FORBIDDEN);
        }

        asset.setStatus(MediaAsset.Status.DELETED);
        mediaAssetRepository.save(asset);
        // En producción: también eliminar de S3 via SDK
    }

    private void validateMedia(String mimeType, long sizeBytes) {
        boolean isImage = ALLOWED_IMAGE_TYPES.contains(mimeType);
        boolean isVideo = ALLOWED_VIDEO_TYPES.contains(mimeType);

        if (!isImage && !isVideo) {
            throw new BusinessException("Tipo de archivo no permitido: " + mimeType,
                    "INVALID_MIME_TYPE", HttpStatus.BAD_REQUEST);
        }

        if (isImage && sizeBytes > MAX_IMAGE_BYTES) {
            throw new BusinessException("Imagen excede el límite de 10MB",
                    "FILE_TOO_LARGE", HttpStatus.BAD_REQUEST);
        }

        if (isVideo && sizeBytes > MAX_VIDEO_BYTES) {
            throw new BusinessException("Video excede el límite de 100MB",
                    "FILE_TOO_LARGE", HttpStatus.BAD_REQUEST);
        }
    }
}
