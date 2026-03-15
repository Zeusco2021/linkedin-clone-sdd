package com.linkedinclone.job.property;

import com.linkedinclone.common.exception.BusinessException;
import com.linkedinclone.common.outbox.OutboxEventPublisher;
import com.linkedinclone.common.featureflags.FeatureFlagService;
import com.linkedinclone.job.domain.model.Job;
import com.linkedinclone.job.domain.model.JobApplication;
import com.linkedinclone.job.repository.JobApplicationRepository;
import com.linkedinclone.job.repository.JobRepository;
import net.jqwik.api.*;
import org.springframework.http.HttpStatus;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Property-based tests for Job Service using jqwik.
 *
 * Validates: Requirements R6 — a user cannot apply to the same job twice.
 */
class JobPropertyTest {

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    private Job buildActiveJob(Long jobId, Long companyId, Long posterId) {
        return Job.builder()
                .id(jobId)
                .companyId(companyId)
                .posterId(posterId)
                .title("Software Engineer")
                .description("Job description")
                .status(Job.JobStatus.ACTIVE)
                .build();
    }

    private com.linkedinclone.job.service.JobService buildJobService(
            JobRepository jobRepo,
            JobApplicationRepository applicationRepo) {

        OutboxEventPublisher outbox = mock(OutboxEventPublisher.class);
        FeatureFlagService featureFlags = mock(FeatureFlagService.class);
        when(featureFlags.isEnabled(any())).thenReturn(false);

        return new com.linkedinclone.job.service.JobService(
                jobRepo,
                applicationRepo,
                outbox,
                featureFlags
        );
    }

    // =========================================================================
    // Propiedad 13: un usuario no puede aplicar dos veces a la misma oferta
    //
    // Para cualquier combinación de jobId y applicantId, si ya existe una
    // aplicación previa, el segundo intento debe lanzar BusinessException
    // con HTTP 409 CONFLICT y código "ALREADY_APPLIED".
    //
    // Validates: Requirements R6
    // =========================================================================

    @Property(tries = 100)
    @Label("Propiedad 13: aplicación duplicada siempre produce CONFLICT (409)")
    void duplicateApplicationAlwaysProducesConflict(
            @ForAll("jobIds")       Long jobId,
            @ForAll("applicantIds") Long applicantId) {

        // Arrange: repository reports the (jobId, applicantId) pair already exists
        JobApplicationRepository applicationRepo = mock(JobApplicationRepository.class);
        when(applicationRepo.existsByJobIdAndApplicantId(jobId, applicantId)).thenReturn(true);
        when(applicationRepo.findByIdempotencyKey(any())).thenReturn(Optional.empty());

        JobRepository jobRepo = mock(JobRepository.class);
        when(jobRepo.findById(jobId))
                .thenReturn(Optional.of(buildActiveJob(jobId, 1L, 99L)));

        com.linkedinclone.job.service.JobService service = buildJobService(jobRepo, applicationRepo);

        // Act & Assert: second application must be rejected with 409
        assertThatThrownBy(() ->
                service.applyToJob(jobId, applicantId, "Cover letter", null, null))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> {
                    BusinessException be = (BusinessException) ex;
                    assertThat(be.getHttpStatus())
                            .as("Duplicate application for jobId=%d applicantId=%d must return 409",
                                    jobId, applicantId)
                            .isEqualTo(HttpStatus.CONFLICT);
                    assertThat(be.getErrorCode())
                            .as("Error code must be ALREADY_APPLIED")
                            .isEqualTo("ALREADY_APPLIED");
                });
    }

    // =========================================================================
    // Propiedad 13b: primera aplicación siempre tiene éxito (complementaria)
    //
    // Para cualquier combinación de jobId y applicantId sin aplicación previa,
    // el primer intento debe persistir correctamente y retornar la aplicación.
    //
    // Validates: Requirements R6
    // =========================================================================

    @Property(tries = 100)
    @Label("Propiedad 13b: primera aplicación siempre tiene éxito")
    void firstApplicationAlwaysSucceeds(
            @ForAll("jobIds")       Long jobId,
            @ForAll("applicantIds") Long applicantId) {

        // Arrange: no prior application exists
        JobApplicationRepository applicationRepo = mock(JobApplicationRepository.class);
        when(applicationRepo.existsByJobIdAndApplicantId(jobId, applicantId)).thenReturn(false);
        when(applicationRepo.findByIdempotencyKey(any())).thenReturn(Optional.empty());

        Job job = buildActiveJob(jobId, 1L, 99L);

        JobApplication saved = JobApplication.builder()
                .id(1L)
                .job(job)
                .applicantId(applicantId)
                .status(JobApplication.Status.PENDING)
                .build();
        when(applicationRepo.save(any(JobApplication.class))).thenReturn(saved);

        JobRepository jobRepo = mock(JobRepository.class);
        when(jobRepo.findById(jobId)).thenReturn(Optional.of(job));

        com.linkedinclone.job.service.JobService service = buildJobService(jobRepo, applicationRepo);

        // Act
        JobApplication result = service.applyToJob(jobId, applicantId, "Cover letter", null, null);

        // Assert: application was created with PENDING status for the correct applicant
        assertThat(result).isNotNull();
        assertThat(result.getApplicantId())
                .as("Application must belong to applicantId=%d", applicantId)
                .isEqualTo(applicantId);
        assertThat(result.getStatus())
                .as("New application must have PENDING status")
                .isEqualTo(JobApplication.Status.PENDING);
    }

    // =========================================================================
    // Arbitraries / Providers
    // =========================================================================

    @Provide
    Arbitrary<Long> jobIds() {
        return Arbitraries.longs().between(1L, 10_000L);
    }

    @Provide
    Arbitrary<Long> applicantIds() {
        return Arbitraries.longs().between(1L, 10_000L);
    }
}
