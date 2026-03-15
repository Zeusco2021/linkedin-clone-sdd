package com.linkedinclone.post.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.linkedinclone.post.dto.response.PostResponse;
import com.linkedinclone.post.repository.PostRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Feed Service — Fan-out on Read con caché Redis (TTL 5 min).
 * Obtiene IDs de conexiones del User Service via HTTP interno.
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class FeedService {

    private static final String FEED_CACHE_PREFIX = "feed:";
    private static final long   FEED_TTL_MINUTES  = 5;

    private final PostRepository postRepository;
    private final PostQueryService postQueryService;
    private final RedisTemplate<String, Object> redisTemplate;
    private final ObjectMapper objectMapper;

    /**
     * Obtiene el feed de un usuario.
     * Fan-out on Read: consulta posts de las conexiones del usuario.
     *
     * @param userId       ID del usuario
     * @param connectionIds IDs de conexiones (provistos por el API Gateway / BFF)
     * @param blockedIds    IDs de usuarios bloqueados
     * @param pageable      Paginación
     */
    @SuppressWarnings("unchecked")
    public Page<PostResponse> getFeed(Long userId, List<Long> connectionIds,
                                      List<Long> blockedIds, Pageable pageable) {
        String cacheKey = FEED_CACHE_PREFIX + userId + ":" + pageable.getPageNumber();

        Object cached = redisTemplate.opsForValue().get(cacheKey);
        if (cached != null) {
            log.debug("Feed cache HIT para userId={}", userId);
            List<PostResponse> posts = objectMapper.convertValue(cached,
                    objectMapper.getTypeFactory().constructCollectionType(List.class, PostResponse.class));
            return new PageImpl<>(posts, pageable, posts.size());
        }

        // Incluir posts propios + conexiones, excluir bloqueados
        List<Long> authorIds = new java.util.ArrayList<>(connectionIds);
        authorIds.add(userId);
        authorIds.removeAll(blockedIds);

        if (authorIds.isEmpty()) {
            return Page.empty(pageable);
        }

        Page<PostResponse> feed = postRepository
                .findActiveByAuthorIds(authorIds, pageable)
                .map(post -> postQueryService.getPost(post.getId()));

        // Cachear solo la primera página
        if (pageable.getPageNumber() == 0) {
            redisTemplate.opsForValue().set(cacheKey, feed.getContent(),
                    FEED_TTL_MINUTES, TimeUnit.MINUTES);
        }

        return feed;
    }

    /** Invalida el caché de feed de un usuario (llamado por consumers Kafka). */
    public void evictFeedCache(Long userId) {
        // Eliminar todas las páginas cacheadas del usuario
        redisTemplate.delete(FEED_CACHE_PREFIX + userId + ":0");
        log.debug("Feed cache invalidado para userId={}", userId);
    }
}
