package com.linkedinclone.user.dto.response;

import lombok.Builder;
import lombok.Data;

import java.time.Instant;

@Data
@Builder
public class ConnectionResponse {

    private Long connectionId;
    private Long userId;
    private String fullName;
    private String headline;
    private String profilePhoto;
    private String status;
    private Instant connectedAt;
}
