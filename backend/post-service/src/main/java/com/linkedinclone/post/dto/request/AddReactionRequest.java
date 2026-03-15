package com.linkedinclone.post.dto.request;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class AddReactionRequest {

    @NotNull
    private String type; // LIKE | CELEBRATE | SUPPORT | LOVE | INSIGHTFUL | FUNNY
}
