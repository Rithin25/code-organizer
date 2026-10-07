package com.codeorganizer.dto;

import com.codeorganizer.entity.Question;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;
import org.hibernate.validator.constraints.URL;

import java.util.ArrayList;
import java.util.List;

@Data
public class QuestionRequest {

    private Long id;
    private Long version;

    @NotBlank(message = "Question title is required")
    @Size(max = 255, message = "Question title cannot exceed 255 characters")
    private String title;

    @NotNull(message = "Difficulty is required")
    @Min(value = 1, message = "Difficulty must be between 1 and 5")
    @Max(value = 5, message = "Difficulty must be between 1 and 5")
    private Integer difficulty;

    @Size(max = 1000, message = "Question URL cannot exceed 1000 characters")
    @URL(message = "Question URL must be a valid URL")
    private String questionUrl;

    private List<String> topics = new ArrayList<>();
    private boolean publicQuestion;

    public static QuestionRequest from(Question question) {
        QuestionRequest request = new QuestionRequest();
        request.setId(question.getId());
        request.setVersion(question.getVersion());
        request.setTitle(question.getTitle());
        request.setDifficulty(question.getDifficulty());
        request.setQuestionUrl(question.getQuestionUrl());
        request.setTopics(question.getTopics() == null ? new ArrayList<>() : new ArrayList<>(question.getTopics()));
        request.setPublicQuestion(question.isPublic());
        return request;
    }

}
