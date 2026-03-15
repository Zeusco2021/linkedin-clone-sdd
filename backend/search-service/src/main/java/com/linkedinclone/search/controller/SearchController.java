package com.linkedinclone.search.controller;

import com.linkedinclone.search.dto.SearchResponse;
import com.linkedinclone.search.service.SearchService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/search")
@RequiredArgsConstructor
public class SearchController {

    private final SearchService searchService;

    /**
     * Generic search across all or a specific index type.
     * GET /search?q={query}&type={users|jobs|companies|posts}&page={}&size={}
     */
    @GetMapping
    public ResponseEntity<SearchResponse> search(
            @RequestParam String q,
            @RequestParam(required = false) String type,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ResponseEntity.ok(searchService.search(q, type, page, size));
    }

    /**
     * GET /search/users?skills={skill}&location={loc}
     */
    @GetMapping("/users")
    public ResponseEntity<SearchResponse> searchUsers(
            @RequestParam(required = false) String skills,
            @RequestParam(required = false) String location,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ResponseEntity.ok(searchService.searchUsers(skills, location, page, size));
    }

    /**
     * GET /search/jobs?title={title}&location={loc}&remote={bool}
     */
    @GetMapping("/jobs")
    public ResponseEntity<SearchResponse> searchJobs(
            @RequestParam(required = false) String title,
            @RequestParam(required = false) String location,
            @RequestParam(required = false) Boolean remote,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ResponseEntity.ok(searchService.searchJobs(title, location, remote, page, size));
    }

    /**
     * GET /search/companies?industry={industry}
     */
    @GetMapping("/companies")
    public ResponseEntity<SearchResponse> searchCompanies(
            @RequestParam(required = false) String industry,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ResponseEntity.ok(searchService.searchCompanies(industry, page, size));
    }
}
