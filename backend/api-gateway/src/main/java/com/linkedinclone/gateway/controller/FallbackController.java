package com.linkedinclone.gateway.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

import java.time.Instant;
import java.util.Map;

/**
 * Fallback endpoints invoked by circuit breakers when a downstream service is unavailable.
 */
@RestController
@RequestMapping("/fallback")
public class FallbackController {

    @GetMapping("/{service}")
    public Mono<ResponseEntity<Map<String, Object>>> getFallback(@PathVariable String service) {
        return Mono.just(buildResponse(service));
    }

    @PostMapping("/{service}")
    public Mono<ResponseEntity<Map<String, Object>>> postFallback(@PathVariable String service) {
        return Mono.just(buildResponse(service));
    }

    private ResponseEntity<Map<String, Object>> buildResponse(String service) {
        Map<String, Object> body = Map.of(
                "status", HttpStatus.SERVICE_UNAVAILABLE.value(),
                "error", "Service Unavailable",
                "message", "The " + service + " is temporarily unavailable. Please try again later.",
                "service", service,
                "timestamp", Instant.now().toString()
        );
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(body);
    }
}
