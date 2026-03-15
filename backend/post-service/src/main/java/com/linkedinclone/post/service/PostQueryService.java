package com.linkedinclone.post.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.linkedinclone.common.exception.ResourceNotFoundException;
import com.linkedinclone.post.domain.model.Post;
import com.linkedinclone.post.domain.model.Reaction;
import com.linkedinclone.post.dto.response.PostResponse;
import com.linkedinclone.post.repository.CommentRepository;
import com.linkedinclone.post.repository.PostRepository;
import com.linkedinclone.post.repository.ReactionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/**
 * Query side del patrón CQRS para posts.
 * Implementa Cache-aside con Redis (TTL 10 min por post).
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PostQueryService {

    private static final String POST_CACHE = "post:";
    private static final long   POST_TTL_MINUTES = 10;

    private final PostRepository     postRepository;
    private final ReactionRepository reactionRepository;
    private final CommentRepository  commentRepository;
    private final RedisTemplate<String, Object> redisTemplate;
    private final ObjectMapper objectMapper;

    public PostResponse getPost(Long postId) {
        String cacheKey = POST_CACHE + postId;

        Object cached = redisTemplate.opsForValue().get(cacheKey);
        if (cached != null) {
            return objectMapper.convertValue(cached, PostResponse.class);
        }

        Post post = postRepository.findActiveById(postId)
                .orElseThrow(() -> new ResourceNotFoundException("Post no encontrado id=" + postId));

        PostResponse response = buildResponse(post);
        redisTemplate.opsForValue().set(cacheKey, response, POST_TTL_MINUTES, TimeUnit.MINUTES);

        return response;
    }

    public Page<PostResponse> getPostsByAuthor(Long authorId, Pageable pageable) {
        return postRepository.findActiveByAuthorId(authorId, pageable)
                .map(this::buildResponse);
    }

    public Page<PostResponse> getTrending(Pageable pageable) {
        Instant since = Instant.now().minus(24, ChronoUnit.HOURS);
        return postRepository.findTrending(since, pageable)
                .map(this::buildResponse);
    }

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    private PostResponse buildResponse(Post post) {
        Map<String, Long> reactionsByType = post.getReactions().stream()
                .collect(Collectors.groupingBy(r -> r.getType().name(), Collectors.counting()));

        var topComments = commentRepository
                .findRootCommentsByPostId(post.getId(), Pageable.ofSize(3))
                .stream()
                .map(c -> PostResponse.CommentResponse.builder()
                        .id(c.getId())
                        .authorId(c.getAuthorId())
                        .content(c.getContent())
                        .createdAt(c.getCreatedAt())
                        .replyCount(c.getReplies().size())
                        .build())
                .toList();

        return PostResponse.builder()
                .id(post.getId())
                .authorId(post.getAuthorId())
                .content(post.getContent())
                .mediaUrl(post.getMediaUrl())
                .mediaType(post.getMediaType() != null ? post.getMediaType().name() : null)
                .visibility(post.getVisibility().name())
                .createdAt(post.getCreatedAt())
                .updatedAt(post.getUpdatedAt())
                .reactionCount(post.getReactions().size())
                .commentCount(post.getComments().stream().filter(c -> !c.isDeleted()).count())
                .reactionsByType(reactionsByType)
                .topComments(topComments)
                .build();
    }
}
