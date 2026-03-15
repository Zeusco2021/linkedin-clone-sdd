package com.linkedinclone.bff.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;

import java.util.List;

@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class ProfileResponse {
    // User profile fields
    private Long id;
    private String fullName;
    private String headline;
    private String summary;
    private String location;
    private String profilePicUrl;
    private String bannerUrl;
    private String publicUrl;

    // Aggregated fields
    private long connectionsCount;
    private List<Object> experience;
    private List<Object> skills;
    private List<Object> education;
}
