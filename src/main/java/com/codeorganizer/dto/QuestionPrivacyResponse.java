package com.codeorganizer.dto;

public record QuestionPrivacyResponse(
        boolean success,
        boolean newPrivacy,
        String message
) {
    public static QuestionPrivacyResponse changedTo(boolean publicQuestion) {
        return new QuestionPrivacyResponse(
                true,
                publicQuestion,
                publicQuestion
                        ? "Question made public successfully!"
                        : "Question made private successfully!");
    }
}
