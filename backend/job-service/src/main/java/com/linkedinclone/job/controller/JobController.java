package com.linkedinclone.job.controller;

import com.linkedinclone.common.security.UserPrincipal;
import com.linkedinclone.job.domain.model.Job;
import com.linkedinclone.job.domain.model.JobApplication;
import com.linkedinclone.job.service.JobService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/jobs")
@RequiredArgsConstructor
public class JobController {

    private final JobService jobService;

    /** GET /jobs — buscar empleos con filtros */
    @GetMapping
    public ResponseEntity<Page<Job>> searchJobs(
            @RequestParam(required = false) String title,
            @RequestParam(required = false) String location,
            @RequestParam(required = false) Boolean remote,
            @RequestParam(required = false) String jobType,
            @PageableDefault(size = 20) Pageable pageable) {
        return ResponseEntity.ok(jobService.searchJobs(title, location, remote, jobType, pageable));
    }

    /** GET /jobs/{id} — detalle de empleo */
    @GetMapping("/{id}")
    public ResponseEntity<Job> getJob(@PathVariable Long id) {
        return ResponseEntity.ok(jobService.getJob(id));
    }

    /** POST /jobs — crear empleo */
    @PostMapping
    public ResponseEntity<Job> createJob(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestBody Job job) {
        job.setPosterId(Long.parseLong(principal.getUserId()));
        return ResponseEntity.status(HttpStatus.CREATED).body(jobService.createJob(job));
    }

    /** PUT /jobs/{id} — actualizar empleo */
    @PutMapping("/{id}")
    public ResponseEntity<Job> updateJob(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestBody Job updates) {
        return ResponseEntity.ok(jobService.updateJob(id, Long.parseLong(principal.getUserId()), updates));
    }

    /** DELETE /jobs/{id} — cerrar empleo */
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> closeJob(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal) {
        jobService.closeJob(id, Long.parseLong(principal.getUserId()));
        return ResponseEntity.noContent().build();
    }

    /** POST /jobs/{id}/apply — aplicar a empleo */
    @PostMapping("/{id}/apply")
    public ResponseEntity<JobApplication> applyToJob(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @RequestBody Map<String, String> body) {
        var application = jobService.applyToJob(id, Long.parseLong(principal.getUserId()),
                body.get("coverLetter"), body.get("resumeUrl"), idempotencyKey);
        return ResponseEntity.status(HttpStatus.CREATED).body(application);
    }

    /** GET /jobs/{id}/applications — ver aplicaciones (solo reclutador) */
    @GetMapping("/{id}/applications")
    public ResponseEntity<Page<JobApplication>> getApplications(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal,
            @PageableDefault(size = 20) Pageable pageable) {
        return ResponseEntity.ok(jobService.getApplicationsForJob(
                id, Long.parseLong(principal.getUserId()), pageable));
    }

    /** GET /jobs/recommendations — empleos recomendados por habilidades */
    @GetMapping("/recommendations")
    public ResponseEntity<Page<Job>> getRecommendations(
            @RequestParam(required = false) List<String> skills,
            @PageableDefault(size = 10) Pageable pageable) {
        return ResponseEntity.ok(jobService.getRecommendations(skills, pageable));
    }
}
