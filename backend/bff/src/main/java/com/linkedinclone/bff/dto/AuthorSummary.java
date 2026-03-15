package com.linkedinclone.bff.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;

@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class AuthorSummary {
    private Long id;
    private String fullName;
    private String headline;
    private String profilePicUrl;
    private String publicUrl;
}
