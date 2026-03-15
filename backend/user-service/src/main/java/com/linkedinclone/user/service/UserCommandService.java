package com.linkedinclone.user.service;

import com.linkedinclone.common.exception.ResourceNotFoundException;
import com.linkedinclone.common.featureflags.FeatureFlags;
import com.linkedinclone.common.featureflags.FeatureFlagService;
import com.linkedinclone.common.kafka.KafkaTopics;
import com.linkedinclone.common.outbox.OutboxEventPublisher;
import com.linkedinclone.user.domain.model.*;
import com.linkedinclone.user.dto.request.ExperienceRequest;
import com.linkedinclone.user.dto.request.UpdateProfileRequest;
import com.linkedinclone.user.dto.request.UpdateSkillsRequest;
import com.linkedinclone.user.dto.response.UserProfileResponse;
import com.linkedinclone.user.mapper.UserProfileMapper;
import com.linkedinclone.user.repository.UserProfileRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * Servicio de escritura (Command side del patrón CQRS).
 * Todas las operaciones de escritura invalidan la caché Redis.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UserCommandService {

    private static final String CACHE_PREFIX = "user:profile:";

    private final UserProfileRepository profileRepository;
    private final OutboxEventPublisher  outboxEventPublisher;
    private final UserProfileMapper     mapper;
    private final RedisTemplate<String, Object> redisTemplate;
    private final AuditLogService auditLogService;
    private final FeatureFlagService featureFlagService;

    // -------------------------------------------------------------------------
    // Crear perfil inicial (llamado por consumer Kafka user.registered)
    // -------------------------------------------------------------------------

    @Transactional
    public UserProfile createInitialProfile(Long userId, String email, String fullName) {
        if (profileRepository.findByUserId(userId).isPresent()) {
            log.warn("Perfil ya existe para userId={}, ignorando evento duplicado", userId);
            return profileRepository.findByUserId(userId).get();
        }

        UserProfile profile = UserProfile.builder()
                .userId(userId)
                .email(email)
                .fullName(fullName)
                .build();

        profile = profileRepository.save(profile);
        log.info("Perfil inicial creado para userId={}", userId);
        return profile;
    }

    // -------------------------------------------------------------------------
    // Actualizar perfil
    // -------------------------------------------------------------------------

    @Transactional
    public UserProfileResponse updateProfile(Long userId, UpdateProfileRequest request) {
        UserProfile profile = findByUserId(userId);

        if (request.getFullName()   != null) profile.setFullName(request.getFullName());
        if (request.getHeadline()   != null) profile.setHeadline(request.getHeadline());
        if (request.getAbout()      != null) profile.setAbout(request.getAbout());
        if (request.getLocation()   != null) profile.setLocation(request.getLocation());
        if (request.getWebsiteUrl() != null) profile.setWebsiteUrl(request.getWebsiteUrl());
        if (request.getPhone()      != null) profile.setPhone(request.getPhone());
        if (request.getOpenToWork() != null) profile.setOpenToWork(request.getOpenToWork());

        // Premium accounts feature: only expose premium badge if flag is enabled
        if (request.getPremium() != null) {
            if (featureFlagService.isEnabled(FeatureFlags.PREMIUM_ACCOUNTS)) {
                profile.setPremium(request.getPremium());
            } else {
                log.debug("Premium accounts feature is disabled — ignoring premium flag for userId={}", userId);
            }
        }

        profile = profileRepository.save(profile);

        // Publicar evento + invalidar caché
        outboxEventPublisher.publish(
                "UserProfile", userId.toString(),
                KafkaTopics.USER_PROFILE_UPDATED,
                Map.of("userId", userId, "fullName", profile.getFullName(),
                       "headline", profile.getHeadline() != null ? profile.getHeadline() : "")
        );
        evictCache(userId);

        return mapper.toResponse(profile);
    }

    // -------------------------------------------------------------------------
    // Actualizar habilidades (reemplaza la lista completa)
    // -------------------------------------------------------------------------

    @Transactional
    public UserProfileResponse updateSkills(Long userId, UpdateSkillsRequest request) {
        UserProfile profile = findByUserId(userId);

        profile.getSkills().clear();
        request.getSkills().stream()
                .distinct()
                .map(name -> UserSkill.builder().profile(profile).name(name).build())
                .forEach(profile.getSkills()::add);

        profileRepository.save(profile);
        evictCache(userId);

        return mapper.toResponse(profile);
    }

    // -------------------------------------------------------------------------
    // Agregar experiencia
    // -------------------------------------------------------------------------

    @Transactional
    public UserProfileResponse addExperience(Long userId, ExperienceRequest request) {
        UserProfile profile = findByUserId(userId);

        UserExperience exp = UserExperience.builder()
                .profile(profile)
                .title(request.getTitle())
                .companyName(request.getCompanyName())
                .location(request.getLocation())
                .startDate(request.getStartDate())
                .endDate(request.getEndDate())
                .current(request.isCurrent())
                .description(request.getDescription())
                .build();

        profile.getExperiences().add(exp);
        profileRepository.save(profile);
        evictCache(userId);

        return mapper.toResponse(profile);
    }

    // -------------------------------------------------------------------------
    // Soft delete de cuenta
    // -------------------------------------------------------------------------

    @Transactional
    public void deleteProfile(Long userId) {
        UserProfile profile = findByUserId(userId);
        profile.setDeleted(true);
        profile.setDeletedAt(Instant.now());
        profileRepository.save(profile);

        outboxEventPublisher.publish(
                "UserProfile", userId.toString(),
                KafkaTopics.USER_ACCOUNT_DELETED,
                Map.of("userId", userId)
        );
        auditLogService.logAction(userId, "ACCOUNT_DELETED", "User requested account deletion");
        evictCache(userId);
        log.info("Perfil eliminado (soft delete) para userId={}", userId);
    }

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    private UserProfile findByUserId(Long userId) {
        return profileRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Perfil no encontrado para userId=" + userId));
    }

    private void evictCache(Long userId) {
        redisTemplate.delete(CACHE_PREFIX + userId);
        log.debug("Caché invalidada para userId={}", userId);
    }
}
