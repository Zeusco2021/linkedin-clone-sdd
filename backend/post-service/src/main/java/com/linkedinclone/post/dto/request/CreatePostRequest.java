package com.linkedinclone.post.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class CreatePostRequest {

    @NotBlank
    @Size(max = 3000)
    private String content;

    private String mediaUrl;
    private String mediaType;   // IMAGE | VIDEO | DOCUMENT
    private String visibility;  // PUBLIC | CONNECTIONS | PRIVATE
}
