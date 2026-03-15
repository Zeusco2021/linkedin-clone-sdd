package com.linkedinclone.job.service;

import com.linkedinclone.common.exception.BusinessException;
import com.linkedinclone.common.exception.ResourceNotFoundException;
import com.linkedinclone.common.featureflags.FeatureFlags;
import com.linkedinclone.common.featureflags.FeatureFlagService;
import com.linkedinclone.common.kafka.KafkaTopics;
import com.linkedinclone.common.outbox.OutboxEventPublisher;
import com.linkedinclone.job.domain.model.Job;
import com.linkedinclone.job.domain.model.JobApplication;
import com.linkedinclone.job.repository.JobApplicationRepository;
import com.linkedinclone.job.repository.JobRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class JobService {

    private final JobRepository            jobRepository;
    private final JobApplicationRepository applicationRepository;
    private final OutboxEventPublisher     outboxEventPublisher;
    private final FeatureFlagService       featureFlagService;

    // -------------------------------------------------------------------------
    // CRUD de empleos
    // -------------------------------------------------------------------------

    @Transactional
    public Job createJob(Job job) {
        job = jobRepository.save(job);
        Map<String, Object> jobPayload = new java.util.HashMap<>();
        jobPayload.put("jobId", job.getId());
        jobPayload.put("companyId", job.getCompanyId());
        jobPayload.put("title", job.getTitle());
        jobPayload.put("description", job.getDescription() != null && job.getDescription().length() > 500
                ? job.getDescription().substring(0, 500) : job.getDescription());
        jobPayload.put("location", job.getLocation());
        jobPayload.put("remote", job.isRemote());
        jobPayload.put("employmentType", job.getJobType() != null ? job.getJobType().name() : null);
        jobPayload.put("skills", job.getRequiredSkills());
        outboxEventPublisher.publish("Job", job.getId().toString(), KafkaTopics.JOB_CREATED, jobPayload);
        return job;
    }

    @Transactional(readOnly = true)
    public Page<Job> searchJobs(String title, String location, Boolean remote,
                                String jobType, Pageable pageable) {
        return jobRepository.search(title, location, remote, jobType, pageable);
    }

    @Transactional(readOnly = true)
    public Job getJob(Long jobId) {
        return jobRepository.findById(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("Empleo no encontrado id=" + jobId));
    }

    @Transactional
    public Job updateJob(Long jobId, Long posterId, Job updates) {
        Job job = getJob(jobId);
        if (!job.getPosterId().equals(posterId)) {
            throw new BusinessException("Sin permiso para editar este empleo", "FORBIDDEN", HttpStatus.FORBIDDEN);
        }
        job.setTitle(updates.getTitle());
        job.setDescription(updates.getDescription());
        job.setLocation(updates.getLocation());
        job.setRemote(updates.isRemote());
        job.setJobType(updates.getJobType());
        job.setSalaryMin(updates.getSalaryMin());
        job.setSalaryMax(updates.getSalaryMax());
        return jobRepository.save(job);
    }

    @Transactional
    public void closeJob(Long jobId, Long posterId) {
        Job job = getJob(jobId);
        if (!job.getPosterId().equals(posterId)) {
            throw new BusinessException("Sin permiso", "FORBIDDEN", HttpStatus.FORBIDDEN);
        }
        job.setStatus(Job.JobStatus.CLOSED);
        jobRepository.save(job);
    }

    // -------------------------------------------------------------------------
    // Aplicaciones
    // -------------------------------------------------------------------------

    @Transactional
    public JobApplication applyToJob(Long jobId, Long applicantId,
                                     String coverLetter, String resumeUrl,
                                     String idempotencyKey) {
        // Idempotencia
        if (idempotencyKey != null) {
            var existing = applicationRepository.findByIdempotencyKey(idempotencyKey);
            if (existing.isPresent()) return existing.get();
        }

        // Un usuario no puede aplicar dos veces
        if (applicationRepository.existsByJobIdAndApplicantId(jobId, applicantId)) {
            throw new BusinessException("Ya aplicaste a este empleo",
                    "ALREADY_APPLIED", HttpStatus.CONFLICT);
        }

        Job job = getJob(jobId);
        if (job.getStatus() != Job.JobStatus.ACTIVE) {
            throw new BusinessException("Este empleo no está activo",
                    "JOB_NOT_ACTIVE", HttpStatus.BAD_REQUEST);
        }

        JobApplication application = JobApplication.builder()
                .job(job)
                .applicantId(applicantId)
                .coverLetter(coverLetter)
                .resumeUrl(resumeUrl)
                .idempotencyKey(idempotencyKey)
                .build();

        application = applicationRepository.save(application);

        outboxEventPublisher.publish("JobApplication", application.getId().toString(),
                KafkaTopics.JOB_APPLICATION_SUBMITTED,
                Map.of("applicationId", application.getId(),
                       "jobId", jobId,
                       "applicantId", applicantId,
                       "companyId", job.getCompanyId(),
                       "recruiterId", job.getPosterId()));

        return application;
    }

    @Transactional(readOnly = true)
    public Page<JobApplication> getApplicationsForJob(Long jobId, Long recruiterId, Pageable pageable) {
        Job job = getJob(jobId);
        if (!job.getPosterId().equals(recruiterId)) {
            throw new BusinessException("Sin permiso", "FORBIDDEN", HttpStatus.FORBIDDEN);
        }
        return applicationRepository.findByJobId(jobId, pageable);
    }

    @Transactional(readOnly = true)
    public Page<Job> getRecommendations(List<String> userSkills, Pageable pageable) {
        // AI-powered recommendations require the feature flag to be enabled
        if (featureFlagService.isEnabled(FeatureFlags.AI_JOB_RECOMMENDATIONS)) {
            // AI path: rank by skill match score (skills-weighted query)
            if (userSkills != null && !userSkills.isEmpty()) {
                return jobRepository.findByRequiredSkillsIn(userSkills, pageable);
            }
        }
        // Fallback: return active jobs ordered by creation date
        if (userSkills == null || userSkills.isEmpty()) {
            return jobRepository.findByStatus(Job.JobStatus.ACTIVE, pageable);
        }
        return jobRepository.findByRequiredSkillsIn(userSkills, pageable);
    }
}
