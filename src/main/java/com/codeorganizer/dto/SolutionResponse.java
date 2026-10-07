package com.codeorganizer.dto;

import com.codeorganizer.entity.Solution;

import java.time.LocalDateTime;
import java.util.List;

public record SolutionResponse(
        Long id,
        Long version,
        String description,
        String code,
        LocalDateTime createdAt,
        List<CommentResponse> comments
) {
    public SolutionResponse {
        comments = comments == null ? List.of() : List.copyOf(comments);
    }

    public static SolutionResponse empty() {
        return new SolutionResponse(null, null, null, null, null, List.of());
    }

    public static SolutionResponse from(Solution solution) {
        return new SolutionResponse(
                solution.getId(),
                solution.getVersion(),
                solution.getDescription(),
                solution.getCode(),
                solution.getCreatedAt(),
                solution.getComments() == null ? List.of()
                        : solution.getComments().stream().map(CommentResponse::from).toList());
    }
}
