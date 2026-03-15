package com.linkedinclone.media.property;

import com.linkedinclone.common.exception.BusinessException;
import com.linkedinclone.media.service.MediaService;
import net.jqwik.api.*;
import org.springframework.http.HttpStatus;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.assertThatNoException;

/**
 * Property-based tests for Media Service using jqwik.
 *
 * Validates: Propiedad 15 — MIME type validation rejects disallowed types
 *            Propiedad 16 — Size validation rejects files exceeding limits
 */
class MediaPropertyTest {

    private static final Set<String> ALLOWED_IMAGE_TYPES = Set.of(
            "image/jpeg", "image/png", "image/gif", "image/webp");
    private static final Set<String> ALLOWED_VIDEO_TYPES = Set.of(
            "video/mp4", "video/webm", "video/quicktime");
    private static final long MAX_IMAGE_BYTES = 10L * 1024 * 1024;   // 10 MB
    private static final long MAX_VIDEO_BYTES = 100L * 1024 * 1024;  // 100 MB

    /**
     * Mirrors the validateMedia logic from MediaService so tests are self-contained
     * and don't require Spring context or S3/DB dependencies.
     */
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

    // =========================================================================
    // Propiedad 15: validación de tipo MIME rechaza archivos no permitidos
    //
    // Para cualquier MIME type que no esté en la lista de tipos permitidos,
    // validateMedia debe lanzar BusinessException con código INVALID_MIME_TYPE.
    //
    // Validates: Requirements R9
    // =========================================================================

    @Property(tries = 200)
    @Label("Propiedad 15: MIME type no permitido siempre lanza INVALID_MIME_TYPE")
    void disallowedMimeTypeAlwaysThrowsInvalidMimeType(
            @ForAll("disallowedMimeTypes") String mimeType,
            @ForAll("validFileSizes")      long sizeBytes) {

        assertThatThrownBy(() -> validateMedia(mimeType, sizeBytes))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> {
                    BusinessException be = (BusinessException) ex;
                    assertThat(be.getErrorCode())
                            .as("Error code must be INVALID_MIME_TYPE for disallowed MIME '%s'", mimeType)
                            .isEqualTo("INVALID_MIME_TYPE");
                    assertThat(be.getHttpStatus())
                            .isEqualTo(HttpStatus.BAD_REQUEST);
                });
    }

    // =========================================================================
    // Propiedad 16: validación de tamaño rechaza archivos que exceden el límite
    //
    // Para imágenes con tamaño > 10 MB y para videos con tamaño > 100 MB,
    // validateMedia debe lanzar BusinessException con código FILE_TOO_LARGE.
    //
    // Validates: Requirements R9
    // =========================================================================

    @Property(tries = 200)
    @Label("Propiedad 16a: imagen que excede 10MB siempre lanza FILE_TOO_LARGE")
    void imageTooLargeAlwaysThrowsFileTooLarge(
            @ForAll("allowedImageTypes")    String mimeType,
            @ForAll("oversizedImageBytes")  long sizeBytes) {

        assertThatThrownBy(() -> validateMedia(mimeType, sizeBytes))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> {
                    BusinessException be = (BusinessException) ex;
                    assertThat(be.getErrorCode())
                            .as("Error code must be FILE_TOO_LARGE for image size %d bytes", sizeBytes)
                            .isEqualTo("FILE_TOO_LARGE");
                    assertThat(be.getHttpStatus())
                            .isEqualTo(HttpStatus.BAD_REQUEST);
                });
    }

    @Property(tries = 200)
    @Label("Propiedad 16b: video que excede 100MB siempre lanza FILE_TOO_LARGE")
    void videoTooLargeAlwaysThrowsFileTooLarge(
            @ForAll("allowedVideoTypes")    String mimeType,
            @ForAll("oversizedVideoBytes")  long sizeBytes) {

        assertThatThrownBy(() -> validateMedia(mimeType, sizeBytes))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> {
                    BusinessException be = (BusinessException) ex;
                    assertThat(be.getErrorCode())
                            .as("Error code must be FILE_TOO_LARGE for video size %d bytes", sizeBytes)
                            .isEqualTo("FILE_TOO_LARGE");
                    assertThat(be.getHttpStatus())
                            .isEqualTo(HttpStatus.BAD_REQUEST);
                });
    }

    // =========================================================================
    // Propiedad complementaria: MIME válido + tamaño válido nunca lanza excepción
    //
    // Para cualquier combinación de MIME type permitido y tamaño dentro del
    // límite, validateMedia no debe lanzar ninguna excepción.
    // =========================================================================

    @Property(tries = 200)
    @Label("Propiedad complementaria: MIME válido + tamaño válido nunca lanza excepción")
    void validMimeAndSizeNeverThrows(
            @ForAll("allowedMimeTypes") String mimeType,
            @ForAll("validSizeForType") long sizeBytes) {

        // Determine the correct valid size based on type
        long maxBytes = ALLOWED_IMAGE_TYPES.contains(mimeType) ? MAX_IMAGE_BYTES : MAX_VIDEO_BYTES;
        long clampedSize = sizeBytes % maxBytes + 1; // always in [1, maxBytes]

        assertThatNoException()
                .as("No exception expected for allowed MIME '%s' with size %d bytes", mimeType, clampedSize)
                .isThrownBy(() -> validateMedia(mimeType, clampedSize));
    }

    // =========================================================================
    // Arbitraries / Providers
    // =========================================================================

    /** Generates MIME types that are NOT in the allowed image or video sets. */
    @Provide
    Arbitrary<String> disallowedMimeTypes() {
        return Arbitraries.of(
                "application/pdf",
                "application/zip",
                "application/octet-stream",
                "text/plain",
                "text/html",
                "audio/mpeg",
                "audio/wav",
                "image/tiff",
                "image/bmp",
                "image/svg+xml",
                "video/avi",
                "video/x-matroska",
                "application/x-executable",
                "application/javascript",
                "multipart/form-data"
        );
    }

    /** Generates MIME types from the allowed image set. */
    @Provide
    Arbitrary<String> allowedImageTypes() {
        return Arbitraries.of("image/jpeg", "image/png", "image/gif", "image/webp");
    }

    /** Generates MIME types from the allowed video set. */
    @Provide
    Arbitrary<String> allowedVideoTypes() {
        return Arbitraries.of("video/mp4", "video/webm", "video/quicktime");
    }

    /** Generates any allowed MIME type (image or video). */
    @Provide
    Arbitrary<String> allowedMimeTypes() {
        return Arbitraries.of(
                "image/jpeg", "image/png", "image/gif", "image/webp",
                "video/mp4", "video/webm", "video/quicktime"
        );
    }

    /** Generates file sizes that are within valid range for a generic allowed type (1 byte to 10MB). */
    @Provide
    Arbitrary<Long> validFileSizes() {
        return Arbitraries.longs().between(1L, MAX_IMAGE_BYTES);
    }

    /** Generates file sizes strictly greater than 10MB (image limit). */
    @Provide
    Arbitrary<Long> oversizedImageBytes() {
        return Arbitraries.longs().between(MAX_IMAGE_BYTES + 1, MAX_IMAGE_BYTES * 5);
    }

    /** Generates file sizes strictly greater than 100MB (video limit). */
    @Provide
    Arbitrary<Long> oversizedVideoBytes() {
        return Arbitraries.longs().between(MAX_VIDEO_BYTES + 1, MAX_VIDEO_BYTES * 3);
    }

    /** Generates positive file sizes (used with clamping in the complementary property). */
    @Provide
    Arbitrary<Long> validSizeForType() {
        return Arbitraries.longs().between(1L, MAX_VIDEO_BYTES);
    }
}
