package com.linkedinclone.gateway.filter;

import lombok.extern.slf4j.Slf4j;
import org.reactivestreams.Publisher;
import org.springframework.cloud.gateway.filter.GatewayFilter;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.factory.AbstractGatewayFilterFactory;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.core.io.buffer.DataBufferFactory;
import org.springframework.core.io.buffer.DataBufferUtils;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.http.server.reactive.ServerHttpResponseDecorator;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;
import java.time.Duration;

/**
 * GatewayFilter that provides idempotency for POST requests using Redis.
 *
 * <p>Reads the {@code Idempotency-Key} header. If a cached response exists for
 * that key, it is returned immediately (HTTP 200). Otherwise the request is
 * forwarded and the response body is cached in Redis for 24 hours.
 */
@Slf4j
@Component
public class IdempotencyFilter extends AbstractGatewayFilterFactory<IdempotencyFilter.Config> {

    private static final String IDEMPOTENCY_HEADER = "Idempotency-Key";
    private static final String REDIS_KEY_PREFIX = "idempotency:";
    private static final Duration CACHE_TTL = Duration.ofHours(24);

    private final ReactiveStringRedisTemplate redisTemplate;

    public IdempotencyFilter(ReactiveStringRedisTemplate redisTemplate) {
        super(Config.class);
        this.redisTemplate = redisTemplate;
    }

    @Override
    public GatewayFilter apply(Config config) {
        return (exchange, chain) -> {
            // Only apply to POST requests
            if (!HttpMethod.POST.equals(exchange.getRequest().getMethod())) {
                return chain.filter(exchange);
            }

            String idempotencyKey = exchange.getRequest().getHeaders().getFirst(IDEMPOTENCY_HEADER);
            if (idempotencyKey == null || idempotencyKey.isBlank()) {
                return chain.filter(exchange);
            }

            String redisKey = REDIS_KEY_PREFIX + idempotencyKey;

            return redisTemplate.opsForValue().get(redisKey)
                    .flatMap(cachedBody -> {
                        log.debug("Idempotency cache hit for key: {}", idempotencyKey);
                        return writeCachedResponse(exchange, cachedBody);
                    })
                    .switchIfEmpty(
                            Mono.defer(() -> forwardAndCache(exchange, chain, redisKey))
                    );
        };
    }

    private Mono<Void> writeCachedResponse(ServerWebExchange exchange, String cachedBody) {
        ServerHttpResponse response = exchange.getResponse();
        response.setStatusCode(HttpStatus.OK);
        response.getHeaders().setContentType(MediaType.APPLICATION_JSON);
        DataBuffer buffer = response.bufferFactory()
                .wrap(cachedBody.getBytes(StandardCharsets.UTF_8));
        return response.writeWith(Mono.just(buffer));
    }

    private Mono<Void> forwardAndCache(ServerWebExchange exchange, GatewayFilterChain chain, String redisKey) {
        ServerHttpResponse originalResponse = exchange.getResponse();
        DataBufferFactory bufferFactory = originalResponse.bufferFactory();

        ServerHttpResponseDecorator decoratedResponse = new ServerHttpResponseDecorator(originalResponse) {
            @Override
            public Mono<Void> writeWith(Publisher<? extends DataBuffer> body) {
                if (body instanceof Flux) {
                    Flux<? extends DataBuffer> fluxBody = (Flux<? extends DataBuffer>) body;
                    return super.writeWith(
                            DataBufferUtils.join(fluxBody).flatMapMany(dataBuffer -> {
                                byte[] bytes = new byte[dataBuffer.readableByteCount()];
                                dataBuffer.read(bytes);
                                DataBufferUtils.release(dataBuffer);
                                String responseBody = new String(bytes, StandardCharsets.UTF_8);
                                log.debug("Caching idempotency response for key: {}", redisKey);
                                redisTemplate.opsForValue()
                                        .set(redisKey, responseBody, CACHE_TTL)
                                        .subscribe();
                                return Flux.just(bufferFactory.wrap(bytes));
                            })
                    );
                }
                return super.writeWith(body);
            }
        };

        return chain.filter(exchange.mutate().response(decoratedResponse).build());
    }

    public static class Config {
        // no config properties needed
    }
}
