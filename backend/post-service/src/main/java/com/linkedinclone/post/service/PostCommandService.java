package com.linkedinclone.post.service;

import com.linkedinclone.common.exception.BusinessException;
import com.linkedinclone.common.exception.ResourceNotFoundException;
import com.linkedinclone.common.featureflags.FeatureFlags;
import com.linkedinclone.common.featureflags.FeatureFlagService;
import com.linkedinclone.common.kafka.KafkaTopics;
import com.linkedinclone.common.outbox.OutboxEventPublisher;
import com.linkedinclone.post.domain.model.*;
import com.linkedinclone.post.dto.request.AddReactionRequest;
import com.linkedinclone.post.dto.request.CreatePostRequest;
import com.linkedinclone.post.dto.response.PostResponse;
import com.linkedinclone.post.repository.CommentRepository;
import com.linkedinclone.post.repository.PostRepository;
import com.linkedinclone.post.repository.ReactionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Map;

/**
 * Command side del patrón CQRS para posts.
 * Todas las escrituras invalidan la caché Redis correspondiente.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PostCommandService {

    private static final String POST_CACHE = "post:";

    private final PostRepository     postRepository;
    private final ReactionRepository reactionRepository;
    private final CommentRepository  commentRepository;
    private final OutboxEventPublisher outboxEventPublisher;
    private final RedisTemplate<String, Object> redisTemplate;
    private final FeatureFlagService featureFlagService;

    // -------------------------------------------------------------------------
    // Crear post
    // -------------------------------------------------------------------------

    @Transactional
    public Post createPost(Long authorId, CreatePostRequest request) {
        // Feature flag: video posts require the flag to be enabled
        if (request.getMediaType() != null && "VIDEO".equalsIgnoreCase(request.getMediaType())) {
            if (!featureFlagService.isEnabled(FeatureFlags.VIDEO_POSTS)) {
                throw new BusinessException("La funcionalidad de video posts no está disponible",
                        "FEATURE_DISABLED", HttpStatus.FORBIDDEN);
            }
        }

        Post post = Post.builder()
                .authorId(authorId)
                .content(request.getContent())
                .mediaUrl(request.getMediaUrl())
                .mediaType(request.getMediaType() != null
                        ? Post.MediaType.valueOf(request.getMediaType()) : null)
                .visibility(request.getVisibility() != null
                        ? Post.Visibility.valueOf(request.getVisibility()) : Post.Visibility.PUBLIC)
                .build();

        post = postRepository.save(post);

        outboxEventPublisher.publish(
                "Post", post.getId().toString(),
                KafkaTopics.POST_CREATED,
                Map.of("postId", post.getId(),
                       "authorId", authorId,
                       "content", post.getContent().length() > 500
                               ? post.getContent().substring(0, 500) : post.getContent(),
                       "visibility", post.getVisibility().name(),
                       "createdAt", post.getCreatedAt().toString())
        );

        log.info("Post creado id={} por authorId={}", post.getId(), authorId);
        return post;
    }

    // -------------------------------------------------------------------------
    // Actualizar post
    // -------------------------------------------------------------------------

    @Transactional
    public Post updatePost(Long postId, Long authorId, String newContent) {
        Post post = findActivePost(postId);

        if (!post.getAuthorId().equals(authorId)) {
            throw new BusinessException("No tienes permiso para editar este post",
                    "FORBIDDEN", HttpStatus.FORBIDDEN);
        }

        post.setContent(newContent);
        post = postRepository.save(post);

        outboxEventPublisher.publish(
                "Post", post.getId().toString(),
                KafkaTopics.POST_UPDATED,
                Map.of("postId", post.getId(), "authorId", authorId)
        );

        evictPostCache(postId);
        return post;
    }

    // -------------------------------------------------------------------------
    // Eliminar post (soft delete)
    // -------------------------------------------------------------------------

    @Transactional
    public void deletePost(Long postId, Long authorId) {
        Post post = findActivePost(postId);

        if (!post.getAuthorId().equals(authorId)) {
            throw new BusinessException("No tienes permiso para eliminar este post",
                    "FORBIDDEN", HttpStatus.FORBIDDEN);
        }

        post.setDeletedAt(Instant.now());
        postRepository.save(post);

        outboxEventPublisher.publish(
                "Post", post.getId().toString(),
                KafkaTopics.POST_DELETED,
                Map.of("postId", postId, "authorId", authorId)
        );

        evictPostCache(postId);
        log.info("Post eliminado (soft delete) id={}", postId);
    }

    // -------------------------------------------------------------------------
    // Reacciones — upsert (máximo una por usuario)
    // -------------------------------------------------------------------------

    @Transactional
    public void upsertReaction(Long postId, Long userId, AddReactionRequest request) {
        Post post = findActivePost(postId);
        Reaction.Type type = Reaction.Type.valueOf(request.getType());

        reactionRepository.findByPostIdAndUserId(postId, userId).ifPresentOrElse(
                existing -> {
                    existing.setType(type);
                    reactionRepository.save(existing);
                },
                () -> {
                    Reaction reaction = Reaction.builder()
                            .post(post)
                            .userId(userId)
                            .type(type)
                            .build();
                    reactionRepository.save(reaction);

                    outboxEventPublisher.publish(
                            "Post", postId.toString(),
                            KafkaTopics.POST_REACTION_ADDED,
                            Map.of("postId", postId, "userId", userId, "type", type.name(),
                                   "authorId", post.getAuthorId())
                    );
                }
        );

        evictPostCache(postId);
    }

    // -------------------------------------------------------------------------
    // Agregar comentario
    // -------------------------------------------------------------------------

    @Transactional
    public Comment addComment(Long postId, Long authorId, String content, Long parentId) {
        Post post = findActivePost(postId);

        Comment parent = null;
        if (parentId != null) {
            parent = commentRepository.findById(parentId)
                    .orElseThrow(() -> new ResourceNotFoundException("Comentario padre no encontrado"));
        }

        Comment comment = Comment.builder()
                .post(post)
                .parent(parent)
                .authorId(authorId)
                .content(content)
                .build();

        comment = commentRepository.save(comment);

        outboxEventPublisher.publish(
                "Post", postId.toString(),
                KafkaTopics.POST_COMMENT_ADDED,
                Map.of("postId", postId, "commentId", comment.getId(), "authorId", authorId,
                       "postAuthorId", post.getAuthorId())
        );

        evictPostCache(postId);
        return comment;
    }

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    private Post findActivePost(Long postId) {
        return postRepository.findActiveById(postId)
                .orElseThrow(() -> new ResourceNotFoundException("Post no encontrado id=" + postId));
    }

    private void evictPostCache(Long postId) {
        redisTemplate.delete(POST_CACHE + postId);
    }
}
