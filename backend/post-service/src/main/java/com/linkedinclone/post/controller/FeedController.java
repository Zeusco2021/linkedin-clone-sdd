package com.linkedinclone.post.controller;

import com.linkedinclone.common.security.UserPrincipal;
import com.linkedinclone.post.dto.response.PostResponse;
import com.linkedinclone.post.service.FeedService;
import com.linkedinclone.post.service.PostQueryService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/feed")
@RequiredArgsConstructor
public class FeedController {

    private final FeedService      feedService;
    private final PostQueryService postQueryService;

    /**
     * GET /feed — feed personalizado del usuario.
     * Los connectionIds y blockedIds son provistos por el API Gateway
     * a través de headers internos (X-Connection-Ids, X-Blocked-Ids).
     */
    @GetMapping
    public ResponseEntity<Page<PostResponse>> getFeed(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestHeader(value = "X-Connection-Ids", required = false, defaultValue = "") String connectionIdsHeader,
            @RequestHeader(value = "X-Blocked-Ids",    required = false, defaultValue = "") String blockedIdsHeader,
            @PageableDefault(size = 20) Pageable pageable) {

        Long userId = Long.parseLong(principal.getUserId());
        List<Long> connectionIds = parseIds(connectionIdsHeader);
        List<Long> blockedIds    = parseIds(blockedIdsHeader);

        return ResponseEntity.ok(feedService.getFeed(userId, connectionIds, blockedIds, pageable));
    }

    /** GET /feed/trending — posts más populares en 24h */
    @GetMapping("/trending")
    public ResponseEntity<Page<PostResponse>> getTrending(
            @PageableDefault(size = 20) Pageable pageable) {
        return ResponseEntity.ok(postQueryService.getTrending(pageable));
    }

    private List<Long> parseIds(String header) {
        if (header == null || header.isBlank()) return List.of();
        return java.util.Arrays.stream(header.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .map(Long::parseLong)
                .toList();
    }
}
