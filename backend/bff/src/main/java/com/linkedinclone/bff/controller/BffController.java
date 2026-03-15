package com.linkedinclone.bff.controller;

import com.linkedinclone.bff.dto.FeedResponse;
import com.linkedinclone.bff.dto.HomeResponse;
import com.linkedinclone.bff.dto.ProfileResponse;
import com.linkedinclone.bff.service.BffService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/bff")
@RequiredArgsConstructor
public class BffController {

    private final BffService bffService;

    /**
     * GET /bff/feed
     * Aggregated feed: posts + author profiles + reaction counts.
     */
    @GetMapping("/feed")
    public Mono<ResponseEntity<FeedResponse>> getFeed(
            @RequestHeader(value = "Authorization", required = false) String authHeader,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return bffService.getAggregatedFeed(authHeader, page, size)
                .map(ResponseEntity::ok);
    }

    /**
     * GET /bff/profile/{userId}
     * Aggregated profile: user data + connections count + experience + skills.
     */
    @GetMapping("/profile/{userId}")
    public Mono<ResponseEntity<ProfileResponse>> getProfile(
            @PathVariable Long userId,
            @RequestHeader(value = "Authorization", required = false) String authHeader) {
        return bffService.getAggregatedProfile(userId, authHeader)
                .map(ResponseEntity::ok)
                .defaultIfEmpty(ResponseEntity.notFound().build());
    }

    /**
     * GET /bff/home
     * Aggregated home: feed + connection suggestions + job recommendations (parallel).
     */
    @GetMapping("/home")
    public Mono<ResponseEntity<HomeResponse>> getHome(
            @RequestHeader(value = "X-User-Id", required = false) String userId,
            @RequestHeader(value = "Authorization", required = false) String authHeader) {
        Long userIdLong = userId != null ? Long.parseLong(userId) : 0L;
        return bffService.getAggregatedHome(userIdLong, authHeader)
                .map(ResponseEntity::ok);
    }
}
