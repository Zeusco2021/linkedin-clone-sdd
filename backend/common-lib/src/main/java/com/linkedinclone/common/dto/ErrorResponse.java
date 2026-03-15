package com.linkedinclone.common.dto;

import lombok.Builder;
import lombok.Getter;

import java.time.Instant;
import java.util.List;

@Getter
@Builder
public class ErrorResponse {

    private final int status;
    private final String errorCode;
    private final String message;
    private final List<String> details;

    @Builder.Default
    private final Instant timestamp = Instant.now();

    public static ErrorResponse of(int status, String errorCode, String message) {
        return ErrorResponse.builder()
                .status(status)
                .errorCode(errorCode)
                .message(message)
                .build();
    }
}
