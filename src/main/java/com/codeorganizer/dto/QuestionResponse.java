package com.codeorganizer.dto;

import com.codeorganizer.entity.Question;

import java.io.Serializable;
import java.util.List;

public record QuestionResponse(
        Long id,
        Long version,
        String title,
        Integer difficulty,
        String questionUrl,
        List<String> topics,
        boolean publicQuestion,
        boolean hasSolution
) implements Serializable {

    public QuestionResponse {
        topics = topics == null ? List.of() : List.copyOf(topics);
    }

    public boolean isPublic() {
        return publicQuestion;
    }

    private static boolean hasSolutionContent(Question question) {
        if (question.getSolution() == null) {
            return false;
        }
        String code = question.getSolution().getCode();
        String description = question.getSolution().getDescription();
        return (code != null && !code.isBlank()) || (description != null && !description.isBlank());
    }

    public static QuestionResponse from(Question question) {
        return new QuestionResponse(
                question.getId(),
                question.getVersion(),
                question.getTitle(),
                question.getDifficulty(),
                question.getQuestionUrl(),
                question.getTopics(),
                question.isPublic(),
                hasSolutionContent(question));
    }
}
