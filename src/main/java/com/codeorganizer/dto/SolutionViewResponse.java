package com.codeorganizer.dto;

public record SolutionViewResponse(
        QuestionResponse question,
        SolutionResponse solution,
        UserProfileResponse currentUser,
        boolean owner,
        boolean hasUpvoted,
        long upvoteCount
) {}
