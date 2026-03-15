package com.linkedinclone.user.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.linkedinclone.common.exception.ResourceNotFoundException;
import com.linkedinclone.user.domain.model.UserProfile;
import com.linkedinclone.user.dto.response.UserProfileResponse;
import com.linkedinclone.user.mapper.UserProfileMapper;
import com.linkedinclone.user.repository.UserProfileRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.concurrent.TimeUnit;

/**
 * Servicio de lectura (Query side del patrón CQRS).
 * Implementa Cache-aside con Redis (TTL 30 min).
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class UserQueryService {

    private static final String CACHE_PREFIX = "user:profile:";
    private static final long   CACHE_TTL_MINUTES = 30;

    private final UserProfileRepository profileRepository;
    private final UserProfileMapper     mapper;
    private final RedisTemplate<String, Object> redisTemplate;
    private final ObjectMapper objectMapper;

    public UserProfileResponse getProfile(Long userId) {
        String cacheKey = CACHE_PREFIX + userId;

        // 1. Intentar desde caché
        Object cached = redisTemplate.opsForValue().get(cacheKey);
        if (cached != null) {
            log.debug("Cache HIT para perfil userId={}", userId);
            return objectMapper.convertValue(cached, UserProfileResponse.class);
        }

        // 2. Leer desde DB con JOIN FETCH
        UserProfile profile = profileRepository.findByUserIdWithDetails(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Perfil no encontrado para userId=" + userId));

        UserProfileResponse response = mapper.toResponse(profile);

        // 3. Guardar en caché
        redisTemplate.opsForValue().set(cacheKey, response, CACHE_TTL_MINUTES, TimeUnit.MINUTES);
        log.debug("Cache MISS — perfil userId={} guardado en Redis", userId);

        return response;
    }

    /** Obtiene perfil por ID interno de la tabla user_profiles. */
    public UserProfileResponse getProfileById(Long profileId) {
        UserProfile profile = profileRepository.findById(profileId)
                .orElseThrow(() -> new ResourceNotFoundException("Perfil no encontrado id=" + profileId));
        return mapper.toResponse(profile);
    }
}
