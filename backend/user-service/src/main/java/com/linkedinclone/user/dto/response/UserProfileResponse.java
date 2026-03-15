package com.linkedinclone.user.dto.response;

import lombok.Builder;
import lombok.Data;

import java.time.Instant;
import java.util.List;

@Data
@Builder
public class UserProfileResponse {

    private Long userId;
    private String email;
    private String fullName;
    private String headline;
    private String about;
    private String location;
    private String profilePhoto;
    private String bannerPhoto;
    private String websiteUrl;
    private boolean openToWork;
    private Instant createdAt;

    private List<String> skills;
    private List<ExperienceResponse> experiences;
    private List<EducationResponse> educations;

    @Data @Builder
    public static class ExperienceResponse {
        private Long id;
        private String title;
        private String companyName;
        private String location;
        private String startDate;
        private String endDate;
        private boolean current;
        private String description;
    }

    @Data @Builder
    public static class EducationResponse {
        private Long id;
        private String institution;
        private String degree;
        private String fieldStudy;
        private Short startYear;
        private Short endYear;
        private String description;
    }
}
