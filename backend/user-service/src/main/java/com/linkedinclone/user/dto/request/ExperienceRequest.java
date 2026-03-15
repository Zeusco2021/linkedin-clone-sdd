package com.linkedinclone.user.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDate;

@Data
public class ExperienceRequest {

    @NotBlank
    private String title;

    @NotBlank
    private String companyName;

    private String location;

    @NotNull
    private LocalDate startDate;

    private LocalDate endDate;

    private boolean current;

    private String description;
}
