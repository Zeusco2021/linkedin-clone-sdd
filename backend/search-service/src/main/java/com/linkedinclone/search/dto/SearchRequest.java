package com.linkedinclone.search.dto;

import lombok.Data;

@Data
public class SearchRequest {
    private String query;
    private String type;   // users | jobs | companies | posts
    private int page = 0;
    private int size = 10;

    // User filters
    private String skills;
    private String location;

    // Job filters
    private String title;
    private Boolean remote;

    // Company filters
    private String industry;
}
