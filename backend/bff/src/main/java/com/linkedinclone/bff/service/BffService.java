package com.linkedinclone.bff.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.linkedinclone.bff.dto.*;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class BffService {

    @Qualifier("postServiceClient")
    private final WebClient postClient;

    @Qualifier("userServiceClient")
    private final WebClient userClient;

    @Qualifier("jobServiceClient")
    private final WebClient jobClient;

    // ─── Feed Aggregation ────────────────────────────────────────────────────

    /**
     * GET /bff/feed
     * Fetches feed posts and enriches each with author profile + reaction counts.
     */
    @CircuitBreaker(name = "post-service", fallbackMethod = "feedFallback")
    public Mono<FeedResponse> getAggregatedFeed(String authHeader, int page, int size) {
        return fetchFeedPosts(authHeader, page, size)
                .flatMap(posts -> enrichPostsWithAuthors(posts, authHeader))
                .map(posts -> new FeedResponse(posts, page, size, posts.size() == size));
    }

    private Mono<List<EnrichedPost>> fetchFeedPosts(String authHeader, int page, int size) {
        return postClient.get()
                .uri(uriBuilder -> uriBuilder
                        .path("/feed")
                        .queryParam("page", page)
                        .queryParam("size", size)
                        .build())
                .header("Authorization", authHeader)
                .retrieve()
                .bodyToMono(JsonNode.class)
                .map(node -> {
                    JsonNode content = node.has("content") ? node.get("content") : node;
                    List<EnrichedPost> posts = new java.util.ArrayList<>();
                    if (content.isArray()) {
                        content.forEach(p -> {
                            EnrichedPost ep = new EnrichedPost();
                            ep.setId(p.path("id").asLong());
                            ep.setAuthorId(p.path("authorId").asLong());
                            ep.setContent(p.path("content").asText());
                            ep.setVisibility(p.path("visibility").asText());
                            posts.add(ep);
                        });
                    }
                    return posts;
                })
                .onErrorResume(e -> {
                    log.warn("Failed to fetch feed posts: {}", e.getMessage());
                    return Mono.just(Collections.emptyList());
                });
    }

    private Mono<List<EnrichedPost>> enrichPostsWithAuthors(List<EnrichedPost> posts, String authHeader) {
        if (posts.isEmpty()) return Mono.just(posts);

        List<Long> authorIds = posts.stream()
                .map(EnrichedPost::getAuthorId)
                .distinct()
                .collect(Collectors.toList());

        return Flux.fromIterable(authorIds)
                .flatMap(authorId -> fetchUserSummary(authorId, authHeader)
                        .onErrorResume(e -> Mono.empty()))
                .collectMap(AuthorSummary::getId)
                .map(authorMap -> {
                    posts.forEach(post -> {
                        AuthorSummary author = authorMap.get(post.getAuthorId());
                        post.setAuthor(author);
                    });
                    return posts;
                });
    }

    private Mono<AuthorSummary> fetchUserSummary(Long userId, String authHeader) {
        return userClient.get()
                .uri("/users/{userId}", userId)
                .header("Authorization", authHeader)
                .retrieve()
                .bodyToMono(JsonNode.class)
                .map(node -> {
                    AuthorSummary summary = new AuthorSummary();
                    summary.setId(node.path("id").asLong());
                    summary.setFullName(node.path("fullName").asText());
                    summary.setHeadline(node.path("headline").asText());
                    summary.setProfilePicUrl(node.path("profilePicUrl").asText(null));
                    summary.setPublicUrl(node.path("publicUrl").asText(null));
                    return summary;
                });
    }

    @SuppressWarnings("unused")
    public Mono<FeedResponse> feedFallback(String authHeader, int page, int size, Throwable t) {
        log.warn("Feed circuit breaker open: {}", t.getMessage());
        return Mono.just(new FeedResponse(Collections.emptyList(), page, size, false));
    }

    // ─── Profile Aggregation ─────────────────────────────────────────────────

    /**
     * GET /bff/profile/{userId}
     * Returns user profile enriched with connections count, experience and skills.
     */
    @CircuitBreaker(name = "user-service", fallbackMethod = "profileFallback")
    public Mono<ProfileResponse> getAggregatedProfile(Long userId, String authHeader) {
        Mono<JsonNode> profileMono = userClient.get()
                .uri("/users/{userId}", userId)
                .header("Authorization", authHeader)
                .retrieve()
                .bodyToMono(JsonNode.class)
                .onErrorResume(e -> {
                    log.warn("Failed to fetch user profile {}: {}", userId, e.getMessage());
                    return Mono.empty();
                });

        Mono<Long> connectionsCountMono = userClient.get()
                .uri(uriBuilder -> uriBuilder
                        .path("/users/{userId}/connections")
                        .queryParam("size", 1)
                        .build(userId))
                .header("Authorization", authHeader)
                .retrieve()
                .bodyToMono(JsonNode.class)
                .map(node -> node.path("totalElements").asLong(0))
                .onErrorReturn(0L);

        return Mono.zip(profileMono, connectionsCountMono)
                .map(tuple -> {
                    JsonNode profile = tuple.getT1();
                    long connectionsCount = tuple.getT2();

                    ProfileResponse response = new ProfileResponse();
                    response.setId(profile.path("id").asLong());
                    response.setFullName(profile.path("fullName").asText());
                    response.setHeadline(profile.path("headline").asText(null));
                    response.setSummary(profile.path("summary").asText(null));
                    response.setLocation(profile.path("location").asText(null));
                    response.setProfilePicUrl(profile.path("profilePicUrl").asText(null));
                    response.setBannerUrl(profile.path("bannerUrl").asText(null));
                    response.setPublicUrl(profile.path("publicUrl").asText(null));
                    response.setConnectionsCount(connectionsCount);

                    // Experience and skills may be embedded in the profile response
                    List<Object> experience = new java.util.ArrayList<>();
                    profile.path("experience").forEach(experience::add);
                    response.setExperience(experience);

                    List<Object> skills = new java.util.ArrayList<>();
                    profile.path("skills").forEach(skills::add);
                    response.setSkills(skills);

                    List<Object> education = new java.util.ArrayList<>();
                    profile.path("education").forEach(education::add);
                    response.setEducation(education);

                    return response;
                });
    }

    @SuppressWarnings("unused")
    public Mono<ProfileResponse> profileFallback(Long userId, String authHeader, Throwable t) {
        log.warn("Profile circuit breaker open for user {}: {}", userId, t.getMessage());
        ProfileResponse empty = new ProfileResponse();
        empty.setId(userId);
        empty.setConnectionsCount(0);
        empty.setExperience(Collections.emptyList());
        empty.setSkills(Collections.emptyList());
        empty.setEducation(Collections.emptyList());
        return Mono.just(empty);
    }

    // ─── Home Aggregation ────────────────────────────────────────────────────

    /**
     * GET /bff/home
     * Returns feed + connection suggestions + job recommendations in parallel.
     */
    public Mono<HomeResponse> getAggregatedHome(Long userId, String authHeader) {
        Mono<FeedResponse> feedMono = getAggregatedFeed(authHeader, 0, 10)
                .onErrorReturn(new FeedResponse(Collections.emptyList(), 0, 10, false));

        Mono<List<Object>> suggestionsMono = userClient.get()
                .uri("/users/{userId}/suggestions", userId)
                .header("Authorization", authHeader)
                .retrieve()
                .bodyToMono(new ParameterizedTypeReference<List<Object>>() {})
                .onErrorReturn(Collections.emptyList());

        Mono<List<Object>> jobsMono = jobClient.get()
                .uri("/jobs/recommendations")
                .header("Authorization", authHeader)
                .retrieve()
                .bodyToMono(JsonNode.class)
                .map(node -> {
                    List<Object> jobs = new java.util.ArrayList<>();
                    JsonNode content = node.has("content") ? node.get("content") : node;
                    if (content.isArray()) content.forEach(jobs::add);
                    return jobs;
                })
                .onErrorReturn(Collections.emptyList());

        return Mono.zip(feedMono, suggestionsMono, jobsMono)
                .map(tuple -> new HomeResponse(tuple.getT1(), tuple.getT2(), tuple.getT3()));
    }
}
