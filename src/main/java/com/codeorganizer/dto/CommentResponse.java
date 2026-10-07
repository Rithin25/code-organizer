package com.codeorganizer.dto;

import com.codeorganizer.entity.Comment;

import java.time.LocalDateTime;
import java.util.List;

public record CommentResponse(
        Long id,
        Long version,
        String content,
        LocalDateTime createdAt,
        boolean deleted,
        LocalDateTime deletedAt,
        UserSummaryResponse user,
        Long parentId,
        List<CommentResponse> replies
) {
    public CommentResponse {
        replies = replies == null ? List.of() : List.copyOf(replies);
    }

    public static CommentResponse from(Comment comment) {
        return new CommentResponse(
                comment.getId(),
                comment.getVersion(),
                comment.getContent(),
                comment.getCreatedAt(),
                comment.isDeleted(),
                comment.getDeletedAt(),
                UserSummaryResponse.from(comment.getUser()),
                comment.getParent() == null ? null : comment.getParent().getId(),
                comment.getReplies() == null ? List.of()
                        : comment.getReplies().stream().map(CommentResponse::from).toList());
    }
}
