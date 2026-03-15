package com.linkedinclone.gateway.filter;

import com.linkedinclone.common.util.JwtUtils;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.gateway.filter.GatewayFilter;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.factory.AbstractGatewayFilterFactory;
import org.springframework.data.redis.core.ReactiveRedisTemplate;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.util.List;

/**
 * GatewayFilter that validates JWT tokens and injects user context headers.
 *
 * <p>Public paths (no token required): /auth/**, /actuator/**
 * <p>For authenticated requests, injects:
 * <ul>
 *   <li>X-User-Id — subject claim from JWT</li>
 *   <li>X-User-Roles — comma-separated roles from JWT</li>
 * </ul>
 * <p>Also checks the JWT blacklist in Redis (populated on logout).
 */
@Slf4j
@Component
public class AuthenticationFilter extends AbstractGatewayFilterFactory<AuthenticationFilter.Config> {

    private static final String BEARER_PREFIX = "Bearer ";
    private static final List<String> PUBLIC_PATHS = List.of("/auth/**", "/actuator/**");
    private static final String BLACKLIST_PREFIX = "jwt:blacklist:";

    private final JwtUtils jwtUtils;
    private final ReactiveRedisTemplate<String, Object> reactiveRedisTemplate;
    private final AntPathMatcher pathMatcher = new AntPathMatcher();

    public AuthenticationFilter(JwtUtils jwtUtils,
                                 ReactiveRedisTemplate<String, Object> reactiveRedisTemplate) {
        super(Config.class);
        this.jwtUtils = jwtUtils;
        this.reactiveRedisTemplate = reactiveRedisTemplate;
    }

    @Override
    public GatewayFilter apply(Config config) {
        return (exchange, chain) -> {
            String path = exchange.getRequest().getURI().getPath();

            if (isPublicPath(path)) {
                return chain.filter(exchange);
            }

            String authHeader = exchange.getRequest().getHeaders().getFirst(HttpHeaders.AUTHORIZATION);

            if (authHeader == null || !authHeader.startsWith(BEARER_PREFIX)) {
                log.debug("Missing or malformed Authorization header for path: {}", path);
                return unauthorized(exchange);
            }

            String token = authHeader.substring(BEARER_PREFIX.length());

            if (!jwtUtils.isValid(token)) {
                log.debug("Invalid or expired JWT for path: {}", path);
                return unauthorized(exchange);
            }

            // Check JWT blacklist in Redis (set on logout)
            return reactiveRedisTemplate.hasKey(BLACKLIST_PREFIX + token)
                    .flatMap(blacklisted -> {
                        if (Boolean.TRUE.equals(blacklisted)) {
                            log.debug("Blacklisted JWT for path: {}", path);
                            return unauthorized(exchange);
                        }

                        String userId = jwtUtils.extractUserId(token);
                        List<String> roles = jwtUtils.extractRoles(token);

                        ServerHttpRequest mutatedRequest = exchange.getRequest().mutate()
                                .header("X-User-Id", userId)
                                .header("X-User-Roles", String.join(",", roles))
                                .build();

                        return chain.filter(exchange.mutate().request(mutatedRequest).build());
                    });
        };
    }

    private boolean isPublicPath(String path) {
        return PUBLIC_PATHS.stream().anyMatch(pattern -> pathMatcher.match(pattern, path));
    }

    private Mono<Void> unauthorized(ServerWebExchange exchange) {
        exchange.getResponse().setStatusCode(HttpStatus.UNAUTHORIZED);
        return exchange.getResponse().setComplete();
    }

    public static class Config {
        // no config properties needed
    }
}
