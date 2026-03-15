package com.linkedinclone.bff.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.util.List;

@Data
@AllArgsConstructor
public class HomeResponse {
    private FeedResponse feed;
    private List<Object> connectionSuggestions;
    private List<Object> jobRecommendations;
}
