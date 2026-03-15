package com.linkedinclone.gateway.config;

import org.springframework.cloud.gateway.filter.ratelimit.KeyResolver;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import reactor.core.publisher.Mono;

/**
 * Key resolvers for Spring Cloud Gateway rate limiting.
 *
 * <p>Two resolvers are provided:
 * <ul>
 *   <li>{@code ipKeyResolver} — rate-limits by client IP (used for public endpoints like /auth)</li>
 *   <li>{@code userKeyResolver} — rate-limits by X-User-Id header (used for authenticated endpoints)</li>
 * </ul>
 */
@Configuration
public class RateLimiterConfig {

    /**
     * Rate-limit by remote IP address. Used for public endpoints.
     */
    @Bean
    @Primary
    public KeyResolver ipKeyResolver() {
        return exchange -> {
            String ip = exchange.getRequest().getRemoteAddress() != null
                    ? exchange.getRequest().getRemoteAddress().getAddress().getHostAddress()
                    : "unknown";
            return Mono.just("ip:" + ip);
        };
    }

    /**
     * Rate-limit by authenticated user ID. Falls back to IP if header is absent.
     */
    @Bean
    public KeyResolver userKeyResolver() {
        return exchange -> {
            String userId = exchange.getRequest().getHeaders().getFirst("X-User-Id");
            if (userId != null && !userId.isBlank()) {
                return Mono.just("user:" + userId);
            }
            String ip = exchange.getRequest().getRemoteAddress() != null
                    ? exchange.getRequest().getRemoteAddress().getAddress().getHostAddress()
                    : "unknown";
            return Mono.just("ip:" + ip);
        };
    }
}
