package com.linkedinclone.auth.service;

import com.linkedinclone.auth.domain.model.AuditLog.AuditAction;
import com.linkedinclone.auth.domain.model.RefreshToken;
import com.linkedinclone.auth.domain.model.UserAuth;
import com.linkedinclone.auth.domain.model.UserAuth.AuthProvider;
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
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.TimeUnit;

@Slf4j
@Service
@RequiredArgsConstructor
public class OAuth2Service {

    private final UserAuthRepository userAuthRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final JwtService jwtService;
    private final AuditLogService auditLogService;
    private final OutboxEventPublisher outboxEventPublisher;
    private final GoogleOAuth2Client googleOAuth2Client;
    private final GitHubOAuth2Client gitHubOAuth2Client;
    private final RedisTemplate<String, Object> redisTemplate;

    @Value("${jwt.refresh-token-ttl-seconds:604800}")
    private long refreshTokenTtlSeconds;

    @Value("${jwt.access-token-ttl-seconds:900}")
    private long accessTokenTtlSeconds;

    /**
     * Handles the OAuth2 Authorization Code callback.
     *
     * @param provider    "google" or "github" (case-insensitive)
     * @param code        Authorization code from the provider
     * @param redirectUri Redirect URI used in the original authorization request
     * @return AuthResponse with JWT access token and refresh token
     */
    @Transactional
    public AuthResponse handleCallback(String provider, String code, String redirectUri) {
        AuthProvider authProvider = resolveProvider(provider);

        // 1. Exchange code for provider access token and fetch user info
        OAuth2UserInfo userInfo = fetchUserInfo(authProvider, code, redirectUri);
        log.debug("OAuth2 user info fetched: provider={}, email={}", authProvider, userInfo.email());

        // 2. Find or create UserAuth
        boolean isNewUser = false;
        UserAuth user;

        Optional<UserAuth> existing = userAuthRepository.findByEmail(userInfo.email());

        if (existing.isPresent()) {
            user = existing.get();
            if (user.getProvider() == AuthProvider.LOCAL) {
                // Link existing local account to OAuth2 provider
                user.setProvider(authProvider);
                user.setProviderId(userInfo.providerId());
                user = userAuthRepository.save(user);
                log.info("Linked local account to OAuth2 provider: userId={}, provider={}", user.getId(), authProvider);
            } else if (user.getProvider() != authProvider) {
                throw new BusinessException(
                        "This email is already registered with a different provider: " + user.getProvider(),
                        "PROVIDER_MISMATCH", HttpStatus.CONFLICT);
            }
            // else: same provider → normal login, no changes needed
        } else {
            // Create new user
            user = UserAuth.builder()
                    .email(userInfo.email())
                    .provider(authProvider)
                    .providerId(userInfo.providerId())
                    .enabled(true)
                    .build();
            user = userAuthRepository.save(user);
            isNewUser = true;
            log.info("New OAuth2 user created: userId={}, provider={}", user.getId(), authProvider);
        }

        // 3. Publish user.registered event for new users (same transaction via outbox)
        if (isNewUser) {
            outboxEventPublisher.publish(
                    "User",
                    user.getId().toString(),
                    KafkaTopics.USER_REGISTERED,
                    Map.of(
                            "userId", user.getId(),
                            "email", user.getEmail(),
                            "fullName", userInfo.name() != null ? userInfo.name() : "",
                            "avatarUrl", userInfo.avatarUrl() != null ? userInfo.avatarUrl() : "",
                            "provider", authProvider.name(),
                            "createdAt", user.getCreatedAt().toString()
                    )
            );
        }

        // 4. Audit log
        auditLogService.log(user.getId(), AuditAction.OAUTH2_LOGIN, null, null);

        // 5. Generate tokens
        String accessToken = jwtService.generateAccessToken(user);
        String refreshTokenValue = jwtService.generateRefreshToken(user);
        saveRefreshToken(user.getId(), refreshTokenValue);

        return AuthResponse.builder()
                .accessToken(accessToken)
                .refreshToken(refreshTokenValue)
                .userId(user.getId())
                .email(user.getEmail())
                .expiresIn(accessTokenTtlSeconds)
                .build();
    }

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    private AuthProvider resolveProvider(String provider) {
        return switch (provider.toLowerCase()) {
            case "google" -> AuthProvider.GOOGLE;
            case "github" -> AuthProvider.GITHUB;
            default -> throw new BusinessException(
                    "Unsupported OAuth2 provider: " + provider,
                    "UNSUPPORTED_PROVIDER", HttpStatus.BAD_REQUEST);
        };
    }

    private OAuth2UserInfo fetchUserInfo(AuthProvider provider, String code, String redirectUri) {
        return switch (provider) {
            case GOOGLE -> {
                String token = googleOAuth2Client.exchangeCodeForToken(code, redirectUri);
                yield googleOAuth2Client.getUserInfo(token);
            }
            case GITHUB -> {
                String token = gitHubOAuth2Client.exchangeCodeForToken(code, redirectUri);
                yield gitHubOAuth2Client.getUserInfo(token);
            }
            default -> throw new BusinessException(
                    "Unsupported OAuth2 provider: " + provider,
                    "UNSUPPORTED_PROVIDER", HttpStatus.BAD_REQUEST);
        };
    }

    private void saveRefreshToken(Long userId, String tokenValue) {
        RefreshToken refreshToken = RefreshToken.builder()
                .userId(userId)
                .token(tokenValue)
                .expiresAt(Instant.now().plusSeconds(refreshTokenTtlSeconds))
                .revoked(false)
                .build();
        refreshTokenRepository.save(refreshToken);

        redisTemplate.opsForValue().set(
                "refresh:" + userId + ":" + tokenValue.substring(tokenValue.length() - 8),
                tokenValue,
                refreshTokenTtlSeconds,
                TimeUnit.SECONDS
        );
    }
}
