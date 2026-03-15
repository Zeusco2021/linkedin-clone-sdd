package com.linkedinclone.post.dto.response;

import lombok.Builder;
import lombok.Data;

import java.time.Instant;
import java.util.List;
import java.util.Map;

@Data
@Builder
public class PostResponse {

    private Long id;
    private Long authorId;
    private String content;
    private String mediaUrl;
    private String mediaType;
    private String visibility;
    private Instant createdAt;
    private Instant updatedAt;

    private long reactionCount;
    private long commentCount;
    private Map<String, Long> reactionsByType;

    private List<CommentResponse> topComments;

    @Data @Builder
    public static class CommentResponse {
        private Long id;
        private Long authorId;
        private String content;
        private Instant createdAt;
        private int replyCount;
    }
}
