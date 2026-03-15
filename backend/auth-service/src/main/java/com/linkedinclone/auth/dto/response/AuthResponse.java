package com.linkedinclone.auth.dto.response;

import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class AuthResponse {

    private final String accessToken;
    private final String refreshToken;
    private final Long userId;
    private final String email;
    private final Long expiresIn;
}
