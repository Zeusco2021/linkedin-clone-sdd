package com.linkedinclone.job.repository;

import com.linkedinclone.job.domain.model.Job;
import com.linkedinclone.job.domain.model.Job.JobStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface JobRepository extends JpaRepository<Job, Long> {

    Page<Job> findByStatus(JobStatus status, Pageable pageable);

    @Query("""
        SELECT j FROM Job j
        WHERE j.status = 'ACTIVE'
          AND (:title    IS NULL OR LOWER(j.title)    LIKE LOWER(CONCAT('%', :title, '%')))
          AND (:location IS NULL OR LOWER(j.location) LIKE LOWER(CONCAT('%', :location, '%')))
          AND (:remote   IS NULL OR j.remote = :remote)
          AND (:jobType  IS NULL OR j.jobType = :jobType)
        ORDER BY j.createdAt DESC
    """)
    Page<Job> search(@Param("title")    String title,
                     @Param("location") String location,
                     @Param("remote")   Boolean remote,
                     @Param("jobType")  String jobType,
                     Pageable pageable);

    /** Recomendaciones basadas en habilidades del usuario. */
    @Query("""
        SELECT DISTINCT j FROM Job j
        JOIN j.requiredSkills s
        WHERE j.status = 'ACTIVE' AND s IN :skills
        ORDER BY j.createdAt DESC
    """)
    Page<Job> findByRequiredSkillsIn(@Param("skills") List<String> skills, Pageable pageable);
}
