package com.linkedinclone.auth.service;

import com.linkedinclone.auth.domain.model.AuditLog.AuditAction;
import com.linkedinclone.auth.domain.model.RefreshToken;
import com.linkedinclone.auth.domain.model.UserAuth;
import com.linkedinclone.auth.dto.request.LoginRequest;
import com.linkedinclone.auth.dto.request.RegisterRequest;
import com.linkedinclone.auth.dto.response.AuthResponse;
import com.linkedinclone.auth.repository.RefreshTokenRepository;
import com.linkedinclone.auth.repository.UserAuthRepository;
import com.linkedinclone.common.exception.BusinessException;
import com.linkedinclone.common.kafka.KafkaTopics;
import com.linkedinclone.common.outbox.OutboxEventPublisher;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.TimeUnit;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuthCommandService {

    private final UserAuthRepository userAuthRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final JwtService jwtService;
    private final AuditLogService auditLogService;
    private final OutboxEventPublisher outboxEventPublisher;
    private final PasswordEncoder passwordEncoder;
    private final RedisTemplate<String, Object> redisTemplate;

    @Value("${jwt.refresh-token-ttl-seconds:604800}")
    private long refreshTokenTtlSeconds;

    @Value("${jwt.access-token-ttl-seconds:900}")
    private long accessTokenTtlSeconds;

    // -------------------------------------------------------------------------
    // Register
    // -------------------------------------------------------------------------

    @Transactional
    public AuthResponse register(RegisterRequest request, String ipAddress, String userAgent) {
        if (userAuthRepository.existsByEmail(request.getEmail())) {
            throw new BusinessException("Email already registered", "EMAIL_ALREADY_EXISTS", HttpStatus.CONFLICT);
        }

        UserAuth user = UserAuth.builder()
                .email(request.getEmail())
                .password(passwordEncoder.encode(request.getPassword()))
                .provider(UserAuth.AuthProvider.LOCAL)
                .enabled(true)
                .build();

        user = userAuthRepository.save(user);

        // Publish outbox event (same transaction)
        outboxEventPublisher.publish(
                "User",
                user.getId().toString(),
                KafkaTopics.USER_REGISTERED,
                Map.of(
                        "userId", user.getId(),
                        "email", user.getEmail(),
                        "fullName", request.getFullName(),
                        "provider", "LOCAL",
                        "createdAt", user.getCreatedAt().toString()
                )
        );

        auditLogService.log(user.getId(), AuditAction.REGISTER, ipAddress, userAgent);

        String accessToken = jwtService.generateAccessToken(user);
        String refreshTokenValue = jwtService.generateRefreshToken(user);

        saveRefreshToken(user.getId(), refreshTokenValue);

        return buildAuthResponse(user, accessToken, refreshTokenValue);
    }

    // -------------------------------------------------------------------------
    // Login
    // -------------------------------------------------------------------------

    @Transactional
    public AuthResponse login(LoginRequest request, String ipAddress, String userAgent) {
        UserAuth user = userAuthRepository.findByEmail(request.getEmail())
                .orElseThrow(() -> new BusinessException(
                        "Invalid credentials", "INVALID_CREDENTIALS", HttpStatus.UNAUTHORIZED));

        if (!passwordEncoder.matches(request.getPassword(), user.getPassword())) {
            throw new BusinessException("Invalid credentials", "INVALID_CREDENTIALS", HttpStatus.UNAUTHORIZED);
        }

        if (!user.isEnabled()) {
            throw new BusinessException("Account is disabled", "ACCOUNT_DISABLED", HttpStatus.FORBIDDEN);
        }

        String accessToken = jwtService.generateAccessToken(user);
        String refreshTokenValue = jwtService.generateRefreshToken(user);

        saveRefreshToken(user.getId(), refreshTokenValue);
        auditLogService.log(user.getId(), AuditAction.LOGIN, ipAddress, userAgent);

        return buildAuthResponse(user, accessToken, refreshTokenValue);
    }

    // -------------------------------------------------------------------------
    // Refresh token
    // -------------------------------------------------------------------------

    @Transactional
    public AuthResponse refreshToken(String refreshTokenValue) {
        RefreshToken stored = refreshTokenRepository.findByToken(refreshTokenValue)
                .orElseThrow(() -> new BusinessException(
                        "Invalid refresh token", "INVALID_REFRESH_TOKEN", HttpStatus.UNAUTHORIZED));

        if (stored.isRevoked()) {
            throw new BusinessException("Refresh token has been revoked", "TOKEN_REVOKED", HttpStatus.UNAUTHORIZED);
        }

        if (stored.isExpired()) {
            throw new BusinessException("Refresh token has expired", "TOKEN_EXPIRED", HttpStatus.UNAUTHORIZED);
        }

        UserAuth user = userAuthRepository.findById(stored.getUserId())
                .orElseThrow(() -> new BusinessException(
                        "User not found", "USER_NOT_FOUND", HttpStatus.NOT_FOUND));

        String newAccessToken = jwtService.generateAccessToken(user);

        return AuthResponse.builder()
                .accessToken(newAccessToken)
                .refreshToken(refreshTokenValue)
                .userId(user.getId())
                .email(user.getEmail())
                .expiresIn(accessTokenTtlSeconds)
                .build();
    }

    // -------------------------------------------------------------------------
    // Logout
    // -------------------------------------------------------------------------

    @Transactional
    public void logout(String userId, String accessToken) {
        Long userIdLong = Long.parseLong(userId);

        // Revoke all refresh tokens in DB
        refreshTokenRepository.findByUserIdAndRevokedFalse(userIdLong)
                .forEach(rt -> {
                    rt.setRevoked(true);
                    refreshTokenRepository.save(rt);
                });

        // Blacklist the access token in Redis until it expires
        if (accessToken != null && jwtService.isTokenValid(accessToken)) {
            Instant expiry = jwtService.extractExpiration(accessToken);
            if (expiry != null) {
                long ttl = Duration.between(Instant.now(), expiry).getSeconds();
                if (ttl > 0) {
                    redisTemplate.opsForValue().set(
                            "jwt:blacklist:" + accessToken, "1", ttl, TimeUnit.SECONDS);
                }
            }
        }

        auditLogService.log(userIdLong, AuditAction.LOGOUT, null, null);
    }

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    private void saveRefreshToken(Long userId, String tokenValue) {
        RefreshToken refreshToken = RefreshToken.builder()
                .userId(userId)
                .token(tokenValue)
                .expiresAt(Instant.now().plusSeconds(refreshTokenTtlSeconds))
                .revoked(false)
                .build();
        refreshTokenRepository.save(refreshToken);

        // Also store in Redis for fast lookup
        redisTemplate.opsForValue().set(
                "refresh:" + userId + ":" + tokenValue.substring(tokenValue.length() - 8),
                tokenValue,
                refreshTokenTtlSeconds,
                TimeUnit.SECONDS
        );
    }

    private AuthResponse buildAuthResponse(UserAuth user, String accessToken, String refreshToken) {
        return AuthResponse.builder()
                .accessToken(accessToken)
                .refreshToken(refreshToken)
                .userId(user.getId())
                .email(user.getEmail())
                .expiresIn(accessTokenTtlSeconds)
                .build();
    }
}
