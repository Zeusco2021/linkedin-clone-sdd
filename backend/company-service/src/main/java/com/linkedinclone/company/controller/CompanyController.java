package com.linkedinclone.company.controller;

import com.linkedinclone.common.security.UserPrincipal;
import com.linkedinclone.company.domain.model.Company;
import com.linkedinclone.company.domain.model.CompanyFollower;
import com.linkedinclone.company.service.CompanyService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/companies")
@RequiredArgsConstructor
public class CompanyController {

    private final CompanyService companyService;

    @GetMapping("/{id}")
    public ResponseEntity<Company> getCompany(@PathVariable Long id) {
        return ResponseEntity.ok(companyService.getCompany(id));
    }

    @GetMapping
    public ResponseEntity<Page<Company>> searchCompanies(
            @RequestParam(required = false) String industry,
            @PageableDefault(size = 20) Pageable pageable) {
        return ResponseEntity.ok(companyService.searchCompanies(industry, pageable));
    }

    @PostMapping
    public ResponseEntity<Company> createCompany(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestBody Company company) {
        company.setOwnerId(Long.parseLong(principal.getUserId()));
        return ResponseEntity.status(HttpStatus.CREATED).body(companyService.createCompany(company));
    }

    @PutMapping("/{id}")
    public ResponseEntity<Company> updateCompany(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestBody Company updates) {
        return ResponseEntity.ok(companyService.updateCompany(id, Long.parseLong(principal.getUserId()), updates));
    }

    @PostMapping("/{id}/follow")
    public ResponseEntity<Void> followCompany(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal) {
        companyService.followCompany(id, Long.parseLong(principal.getUserId()));
        return ResponseEntity.ok().build();
    }

    @DeleteMapping("/{id}/follow")
    public ResponseEntity<Void> unfollowCompany(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal) {
        companyService.unfollowCompany(id, Long.parseLong(principal.getUserId()));
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{id}/followers")
    public ResponseEntity<Page<CompanyFollower>> getFollowers(
            @PathVariable Long id,
            @PageableDefault(size = 20) Pageable pageable) {
        return ResponseEntity.ok(companyService.getFollowers(id, pageable));
    }

    @PostMapping("/{id}/employees/{userId}")
    public ResponseEntity<Void> addEmployee(
            @PathVariable Long id,
            @PathVariable Long userId,
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestBody(required = false) Map<String, String> body) {
        String role = body != null ? body.get("role") : null;
        companyService.addEmployee(id, Long.parseLong(principal.getUserId()), userId, role);
        return ResponseEntity.ok().build();
    }
}
