package com.linkedinclone.user.dto.request;

import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class UpdateProfileRequest {

    @Size(max = 255)
    private String fullName;

    @Size(max = 220)
    private String headline;

    @Size(max = 2000)
    private String about;

    @Size(max = 255)
    private String location;

    @Size(max = 512)
    private String websiteUrl;

    @Size(max = 50)
    private String phone;

    private Boolean openToWork;
}
