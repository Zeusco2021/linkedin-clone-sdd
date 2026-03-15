package com.linkedinclone.bff.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.util.List;

@Data
@AllArgsConstructor
public class FeedResponse {
    private List<EnrichedPost> posts;
    private int page;
    private int size;
    private boolean hasMore;
}
