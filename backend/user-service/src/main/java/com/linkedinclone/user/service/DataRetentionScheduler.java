package com.linkedinclone.user.service;

import com.linkedinclone.user.domain.model.UserProfile;
import com.linkedinclone.user.repository.UserProfileRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

/**
 * Purga diaria de datos GDPR.
 * Elimina permanentemente los perfiles con soft-delete de más de 30 días.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DataRetentionScheduler {

    private static final int RETENTION_DAYS = 30;

    private final UserProfileRepository profileRepository;

    /** Ejecuta todos los días a las 2:00 AM. */
    @Scheduled(cron = "0 0 2 * * *")
    @Transactional
    public void purgeDeletedProfiles() {
        Instant cutoff = Instant.now().minus(RETENTION_DAYS, ChronoUnit.DAYS);
        List<UserProfile> toDelete = profileRepository.findDeletedBefore(cutoff);

        if (toDelete.isEmpty()) {
            log.info("DataRetentionScheduler: no hay perfiles que purgar.");
            return;
        }

        profileRepository.deleteAllInBatch(toDelete);
        log.info("DataRetentionScheduler: {} perfil(es) purgado(s) permanentemente (deleted_at < {}).",
                toDelete.size(), cutoff);
    }
}
