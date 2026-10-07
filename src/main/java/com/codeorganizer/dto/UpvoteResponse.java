package com.codeorganizer.dto;

public record UpvoteResponse(
        boolean success,
        long upvoteCount,
        boolean hasUpvoted,
        String message
) {}
