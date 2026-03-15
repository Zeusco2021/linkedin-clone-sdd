package com.linkedinclone.user.repository;

import com.linkedinclone.user.domain.model.UserProfile;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface UserProfileRepository extends JpaRepository<UserProfile, Long> {

    Optional<UserProfile> findByUserId(Long userId);

    Optional<UserProfile> findByEmail(String email);

    boolean existsByEmail(String email);

    /** Carga perfil con skills, experiencias y educación en una sola query (evita N+1). */
    @Query("""
        SELECT DISTINCT p FROM UserProfile p
        LEFT JOIN FETCH p.skills
        LEFT JOIN FETCH p.experiences
        LEFT JOIN FETCH p.educations
        WHERE p.userId = :userId
    """)
    Optional<UserProfile> findByUserIdWithDetails(@Param("userId") Long userId);

    /**
     * Encuentra perfiles marcados como eliminados cuyo deleted_at es anterior a la fecha dada.
     * Usado por DataRetentionScheduler para purga GDPR.
     * La anotación @SQLRestriction("is_deleted = false") se omite con esta query nativa.
     */
    @Query(value = "SELECT * FROM user_profiles WHERE is_deleted = true AND deleted_at < :cutoff",
           nativeQuery = true)
    List<UserProfile> findDeletedBefore(@Param("cutoff") Instant cutoff);
}
