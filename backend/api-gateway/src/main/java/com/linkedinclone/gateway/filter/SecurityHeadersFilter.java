package com.linkedinclone.gateway.filter;

import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.core.Ordered;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/**
 * GlobalFilter that appends security-related HTTP response headers to every response.
 *
 * <p>Headers added:
 * <ul>
 *   <li>Content-Security-Policy</li>
 *   <li>X-Frame-Options: DENY</li>
 *   <li>X-Content-Type-Options: nosniff</li>
 *   <li>Strict-Transport-Security</li>
 *   <li>Referrer-Policy</li>
 *   <li>Permissions-Policy</li>
 * </ul>
 */
@Component
public class SecurityHeadersFilter implements GlobalFilter, Ordered {

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        return chain.filter(exchange).then(Mono.fromRunnable(() -> {
            HttpHeaders headers = exchange.getResponse().getHeaders();

            headers.set("Content-Security-Policy",
                    "default-src 'self'; " +
                    "script-src 'self'; " +
                    "style-src 'self' 'unsafe-inline'; " +
                    "img-src 'self' data: https:; " +
                    "connect-src 'self'; " +
                    "frame-ancestors 'none'");

            headers.set("X-Frame-Options", "DENY");
            headers.set("X-Content-Type-Options", "nosniff");
            headers.set("Strict-Transport-Security", "max-age=31536000; includeSubDomains; preload");
            headers.set("Referrer-Policy", "strict-origin-when-cross-origin");
            headers.set("Permissions-Policy", "camera=(), microphone=(), geolocation=()");
        }));
    }

    @Override
    public int getOrder() {
        // Run after routing filters so the response is already set up
        return Ordered.LOWEST_PRECEDENCE - 10;
    }
}
