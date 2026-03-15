package com.linkedinclone.auth.controller;

import com.linkedinclone.auth.dto.request.LoginRequest;
import com.linkedinclone.auth.dto.request.RefreshTokenRequest;
import com.linkedinclone.auth.dto.request.RegisterRequest;
import com.linkedinclone.auth.dto.response.AuthResponse;
import com.linkedinclone.auth.service.AuthCommandService;
import com.linkedinclone.auth.service.JwtService;
import com.linkedinclone.auth.service.OAuth2Service;
import com.linkedinclone.common.dto.ApiResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthCommandService authCommandService;
    private final JwtService jwtService;
    private final OAuth2Service oAuth2Service;
    private final RedisTemplate<String, Object> redisTemplate;

    @PostMapping("/register")
    public ResponseEntity<ApiResponse<AuthResponse>> register(
            @Valid @RequestBody RegisterRequest request,
            HttpServletRequest httpRequest) {

        AuthResponse response = authCommandService.register(
                request,
                getClientIp(httpRequest),
                httpRequest.getHeader("User-Agent")
        );
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok(response));
    }

    @PostMapping("/login")
    public ResponseEntity<ApiResponse<AuthResponse>> login(
            @Valid @RequestBody LoginRequest request,
            HttpServletRequest httpRequest) {

        AuthResponse response = authCommandService.login(
                request,
                getClientIp(httpRequest),
                httpRequest.getHeader("User-Agent")
        );
        return ResponseEntity.ok(ApiResponse.ok(response));
    }

    @PostMapping("/refresh")
    public ResponseEntity<ApiResponse<AuthResponse>> refreshToken(
            @Valid @RequestBody RefreshTokenRequest request) {

        AuthResponse response = authCommandService.refreshToken(request.getRefreshToken());
        return ResponseEntity.ok(ApiResponse.ok(response));
    }

    @PostMapping("/logout")
    public ResponseEntity<ApiResponse<Void>> logout(
            @RequestHeader("X-User-Id") String userId,
            @RequestHeader(value = "Authorization", required = false) String authHeader) {

        String token = null;
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            token = authHeader.substring(7);
        }
        authCommandService.logout(userId, token);
        return ResponseEntity.ok(ApiResponse.ok(null));
    }

    @PostMapping("/validate-token")
    public ResponseEntity<Void> validateToken(
            @RequestHeader(value = "Authorization", required = false) String authHeader) {

        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        String token = authHeader.substring(7);
        if (!jwtService.isTokenValid(token)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        // Check JWT blacklist in Redis (set on logout)
        Boolean blacklisted = redisTemplate.hasKey("jwt:blacklist:" + token);
        if (Boolean.TRUE.equals(blacklisted)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        return ResponseEntity.ok().build();
    }

    // -------------------------------------------------------------------------
    // OAuth2 callback
    // -------------------------------------------------------------------------

    @GetMapping("/oauth2/callback/{provider}")
    public ResponseEntity<ApiResponse<AuthResponse>> oauth2Callback(
            @PathVariable String provider,
            @RequestParam String code,
            @RequestParam(name = "redirect_uri", required = false, defaultValue = "") String redirectUri) {

        AuthResponse response = oAuth2Service.handleCallback(provider, code, redirectUri);
        return ResponseEntity.ok(ApiResponse.ok(response));
    }

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    private String getClientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}
