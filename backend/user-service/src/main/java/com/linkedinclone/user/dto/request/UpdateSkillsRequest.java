package com.linkedinclone.user.dto.request;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

@Data
public class UpdateSkillsRequest {

    @NotEmpty
    private List<@Size(max = 100) String> skills;
}
