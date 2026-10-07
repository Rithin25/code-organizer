package com.codeorganizer.dto;

import java.time.LocalDateTime;

public record CommentActionResponse(
        boolean success,
        String message,
        Long commentId,
        String username,
        String content,
        LocalDateTime createdAt,
        Long parentId
) {}
