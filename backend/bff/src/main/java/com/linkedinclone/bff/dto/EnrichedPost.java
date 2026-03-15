package com.linkedinclone.bff.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;

import java.time.Instant;
import java.util.Map;

@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class EnrichedPost {
    private Long id;
    private Long authorId;
    private String content;
    private Object mediaUrls;
    private String visibility;
    private Instant createdAt;
    private Instant updatedAt;

    // Enriched fields
    private AuthorSummary author;
    private Map<String, Long> reactionCounts;
    private long commentCount;
}
