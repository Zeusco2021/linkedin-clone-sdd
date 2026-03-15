package com.linkedinclone.auth.property;

import com.linkedinclone.auth.domain.model.RefreshToken;
import com.linkedinclone.auth.domain.model.UserAuth;
import com.linkedinclone.auth.dto.request.RegisterRequest;
import com.linkedinclone.auth.repository.RefreshTokenRepository;
import com.linkedinclone.auth.repository.UserAuthRepository;
import com.linkedinclone.auth.service.AuditLogService;
import com.linkedinclone.auth.service.AuthCommandService;
import com.linkedinclone.auth.service.JwtService;
import com.linkedinclone.common.exception.BusinessException;
import com.linkedinclone.common.outbox.OutboxEventPublisher;
import com.linkedinclone.common.util.JwtUtils;
import net.jqwik.api.*;
import net.jqwik.api.constraints.AlphaChars;
import net.jqwik.api.constraints.StringLength;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Property-based tests for Auth Service using jqwik.
 *
 * Validates: Requirements 1.1, 1.2, 1.3
 */
class AuthPropertyTest {

    // -------------------------------------------------------------------------
    // Shared helpers
    // -------------------------------------------------------------------------

    private static final String JWT_SECRET =
            "test-secret-key-must-be-at-least-256-bits-long-for-hs256-algorithm";

    /** Build a real JwtUtils backed by the test secret. */
    private JwtUtils jwtUtils() {
        return new JwtUtils(JWT_SECRET);
    }

    /** Build a real JwtService wrapping the real JwtUtils. */
    private JwtService jwtService() {
        return new JwtService(jwtUtils());
    }

    /**
     * Build an AuthCommandService with mocked infrastructure dependencies.
     * The UserAuthRepository mock is provided by the caller so each test can
     * configure it independently.
     */
    private AuthCommandService buildAuthCommandService(
            UserAuthRepository userAuthRepo,
            RefreshTokenRepository refreshTokenRepo) {

        PasswordEncoder encoder = new BCryptPasswordEncoder();

        @SuppressWarnings("unchecked")
        RedisTemplate<String, Object> redis = mock(RedisTemplate.class);
        @SuppressWarnings("unchecked")
        ValueOperations<String, Object> valueOps = mock(ValueOperations.class);
        when(redis.opsForValue()).thenReturn(valueOps);

        AuditLogService auditLog = mock(AuditLogService.class);
        OutboxEventPublisher outbox = mock(OutboxEventPublisher.class);

        return new AuthCommandService(
                userAuthRepo,
                refreshTokenRepo,
                jwtService(),
                auditLog,
                outbox,
                encoder,
                redis
        );
    }

    // =========================================================================
    // Propiedad 1: el mismo email no puede registrarse dos veces
    //
    // Para cualquier email válido, si ya existe en la base de datos,
    // el intento de registro debe lanzar BusinessException con HTTP 409 CONFLICT.
    //
    // Validates: Requirements 1.1
    // =========================================================================

    @Property(tries = 50)
    @Label("Propiedad 1: email duplicado siempre produce CONFLICT (409)")
    void duplicateEmailAlwaysProducesConflict(@ForAll("validEmails") String email) {
        // Arrange: repository reports the email already exists
        UserAuthRepository userAuthRepo = mock(UserAuthRepository.class);
        when(userAuthRepo.existsByEmail(email)).thenReturn(true);

        RefreshTokenRepository refreshTokenRepo = mock(RefreshTokenRepository.class);

        AuthCommandService service = buildAuthCommandService(userAuthRepo, refreshTokenRepo);

        RegisterRequest request = new RegisterRequest();
        request.setEmail(email);
        request.setPassword("SecurePass1!");
        request.setFullName("Test User");

        // Act & Assert
        assertThatThrownBy(() -> service.register(request, "127.0.0.1", "test-agent"))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> {
                    BusinessException be = (BusinessException) ex;
                    assertThat(be.getHttpStatus()).isEqualTo(HttpStatus.CONFLICT);
                    assertThat(be.getErrorCode()).isEqualTo("EMAIL_ALREADY_EXISTS");
                });
    }

    @Provide
    Arbitrary<String> validEmails() {
        // Generate realistic email addresses: localPart@domain.tld
        Arbitrary<String> localPart = Arbitraries.strings()
                .alpha()
                .ofMinLength(3)
                .ofMaxLength(15);
        Arbitrary<String> domain = Arbitraries.strings()
                .alpha()
                .ofMinLength(3)
                .ofMaxLength(10);
        Arbitrary<String> tld = Arbitraries.of("com", "net", "org", "io", "dev");

        return Combinators.combine(localPart, domain, tld)
                .as((lp, d, t) -> lp + "@" + d + "." + t);
    }

    // =========================================================================
    // Propiedad 2: token expirado siempre retorna false en isTokenValid
    //
    // Para cualquier userId y email, un token generado con TTL negativo (ya
    // expirado) debe ser rechazado por JwtService.isTokenValid().
    // El AuthController devuelve 401 cuando isTokenValid() == false.
    //
    // Validates: Requirements 1.2
    // =========================================================================

    @Property(tries = 50)
    @Label("Propiedad 2: token expirado siempre es inválido (→ 401)")
    void expiredTokenIsAlwaysInvalid(
            @ForAll @AlphaChars @StringLength(min = 1, max = 20) String userId,
            @ForAll @AlphaChars @StringLength(min = 3, max = 30) String localPart) {

        String email = localPart + "@example.com";
        JwtUtils utils = jwtUtils();

        // Generate a token that expired 1 second ago (TTL = -1)
        String expiredToken = utils.generateToken(userId, email, java.util.List.of("ROLE_USER"), -1L);

        JwtService service = jwtService();

        // The token must be considered invalid
        boolean valid = service.isTokenValid(expiredToken);

        assertThat(valid)
                .as("Expired token for userId=%s email=%s must be invalid", userId, email)
                .isFalse();
    }

    // =========================================================================
    // Propiedad 3: refresh token revocado siempre retorna 401
    //
    // Para cualquier token string, si el RefreshToken almacenado tiene
    // revoked=true, AuthCommandService.refreshToken() debe lanzar
    // BusinessException con HTTP 401 UNAUTHORIZED.
    //
    // Validates: Requirements 1.3
    // =========================================================================

    @Property(tries = 50)
    @Label("Propiedad 3: refresh token revocado siempre produce UNAUTHORIZED (401)")
    void revokedRefreshTokenAlwaysProducesUnauthorized(
            @ForAll("nonBlankTokenStrings") String tokenValue) {

        // Build a revoked RefreshToken entity
        RefreshToken revokedToken = RefreshToken.builder()
                .id(1L)
                .userId(42L)
                .token(tokenValue)
                .expiresAt(Instant.now().plusSeconds(3600)) // not expired
                .revoked(true)                              // but revoked
                .build();

        RefreshTokenRepository refreshTokenRepo = mock(RefreshTokenRepository.class);
        when(refreshTokenRepo.findByToken(tokenValue)).thenReturn(Optional.of(revokedToken));

        UserAuthRepository userAuthRepo = mock(UserAuthRepository.class);

        AuthCommandService service = buildAuthCommandService(userAuthRepo, refreshTokenRepo);

        // Act & Assert
        assertThatThrownBy(() -> service.refreshToken(tokenValue))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> {
                    BusinessException be = (BusinessException) ex;
                    assertThat(be.getHttpStatus()).isEqualTo(HttpStatus.UNAUTHORIZED);
                    assertThat(be.getErrorCode()).isEqualTo("TOKEN_REVOKED");
                });
    }

    @Provide
    Arbitrary<String> nonBlankTokenStrings() {
        return Arbitraries.strings()
                .alpha()
                .numeric()
                .ofMinLength(10)
                .ofMaxLength(64);
    }
}
