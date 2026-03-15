package com.linkedinclone.auth.service;

import com.linkedinclone.auth.domain.model.UserAuth;
import com.linkedinclone.common.util.JwtUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class JwtService {

    private final JwtUtils jwtUtils;

    @Value("${jwt.access-token-ttl-seconds:900}")
    private long accessTokenTtlSeconds;

    public String generateAccessToken(UserAuth user) {
        return jwtUtils.generateToken(
                user.getId().toString(),
                user.getEmail(),
                List.of("ROLE_USER"),
                accessTokenTtlSeconds
        );
    }

    public String generateRefreshToken(UserAuth user) {
        // Refresh tokens are opaque UUIDs stored in DB/Redis; we generate a signed JWT
        // with a long TTL so the token itself is self-describing but still validated via DB.
        return jwtUtils.generateToken(
                user.getId().toString(),
                user.getEmail(),
                List.of(),
                604800L // 7 days
        );
    }

    public boolean isTokenValid(String token) {
        return jwtUtils.isValid(token);
    }

    public String extractUserId(String token) {
        return jwtUtils.extractUserId(token);
    }

    public java.time.Instant extractExpiration(String token) {
        return jwtUtils.extractExpiration(token);
    }
}
