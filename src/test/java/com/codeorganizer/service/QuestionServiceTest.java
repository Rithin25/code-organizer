package com.codeorganizer.service;

import com.codeorganizer.dto.QuestionRequest;
import com.codeorganizer.dto.QuestionPrivacyResponse;
import com.codeorganizer.dto.QuestionResponse;
import com.codeorganizer.entity.Question;
import com.codeorganizer.entity.User;
import com.codeorganizer.exception.AccessDeniedException;
import com.codeorganizer.exception.ConflictException;
import com.codeorganizer.exception.BusinessException;
import com.codeorganizer.exception.ResourceNotFoundException;
import com.codeorganizer.repository.QuestionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class QuestionServiceTest {

    @Mock
    private QuestionRepository questionRepository;

    @InjectMocks
    private QuestionService questionService;

    private User user;
    private Question question;

    @BeforeEach
    void setUp() {
        user = new User();
        user.setId(1L);
        user.setEmail("test@example.com");
        user.setUsername("testuser");

        question = new Question();
        question.setId(1L);
        question.setTitle("Test Question");
        question.setDifficulty(2);
        question.setQuestionUrl("https://example.com");
        question.setUser(user);
        question.setPublic(true);
        question.setTopics(Arrays.asList("Array", "String"));
    }

    @Test
    void getQuestionsByUser_Success() {
        when(questionRepository.findByUser(user)).thenReturn(Arrays.asList(question));

        List<Question> result = questionService.getQuestionsByUser(user);

        assertThat(result).hasSize(1);
        assertThat(result.get(0)).isEqualTo(question);
    }

    @Test
    void getQuestionsByUser_NullUser_ThrowsException() {
        assertThatThrownBy(() -> questionService.getQuestionsByUser(null))
                .isInstanceOf(BusinessException.class)
                .hasMessage("User cannot be null");
    }

    @Test
    void createQuestion_Success() {
        when(questionRepository.save(any(Question.class))).thenReturn(question);

        QuestionResponse result = questionService.createQuestion(requestFrom(question), user);

        assertThat(result).isNotNull();
        assertThat(result.title()).isEqualTo("Test Question");
        assertThat(result.publicQuestion()).isTrue();
        verify(questionRepository).save(any(Question.class));
    }

    @Test
    void createQuestion_NullQuestion_ThrowsException() {
        assertThatThrownBy(() -> questionService.createQuestion(null, user))
                .isInstanceOf(BusinessException.class)
                .hasMessage("Question cannot be null");
    }

    @Test
    void createQuestion_InvalidTitle_ThrowsException() {
        question.setTitle("");

        assertThatThrownBy(() -> questionService.createQuestion(requestFrom(question), user))
                .isInstanceOf(BusinessException.class)
                .hasMessage("Question title cannot be null or empty");
    }

    @Test
    void createQuestion_InvalidDifficulty_ThrowsException() {
        question.setDifficulty(6);

        assertThatThrownBy(() -> questionService.createQuestion(requestFrom(question), user))
                .isInstanceOf(BusinessException.class)
                .hasMessage("Question difficulty must be between 1 and 5");
    }

    @Test
    void updateQuestion_Success() {
        when(questionRepository.findById(1L)).thenReturn(Optional.of(question));
        QuestionRequest request = requestFrom(question);
        request.setTitle("Updated Question");
        request.setDifficulty(3);
        request.setQuestionUrl("https://updated.com");
        request.setTopics(Arrays.asList("Tree"));
        request.setPublicQuestion(false);

        QuestionResponse result = questionService.updateQuestion(1L, request, user);

        assertThat(result.title()).isEqualTo("Updated Question");
        assertThat(result.difficulty()).isEqualTo(3);
        assertThat(result.publicQuestion()).isFalse();
        verify(questionRepository, never()).save(any());
    }

    @Test
    void updateQuestion_NotOwner_ThrowsException() {
        User differentUser = new User();
        differentUser.setId(2L);
        question.setUser(differentUser);

        when(questionRepository.findById(1L)).thenReturn(Optional.of(question));

        QuestionRequest request = requestFrom(question);
        request.setTitle("Updated Question");
        request.setDifficulty(3);

        assertThatThrownBy(() -> questionService.updateQuestion(1L, request, user))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessage("Access denied: Question does not belong to the user");
    }

    @Test
    void updateQuestion_StaleFormVersion_ThrowsConflict() {
        question.setVersion(2L);
        when(questionRepository.findById(1L)).thenReturn(Optional.of(question));

        QuestionRequest request = requestFrom(question);
        request.setVersion(1L);
        request.setTitle("Updated Question");
        request.setDifficulty(3);

        assertThatThrownBy(() -> questionService.updateQuestion(1L, request, user))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("changed by another request");

        verify(questionRepository, never()).save(any());
    }

    @Test
    void deleteQuestion_Success() {
        when(questionRepository.findById(1L)).thenReturn(Optional.of(question));

        questionService.deleteQuestion(1L, user);

        verify(questionRepository).delete(question);
    }

    @Test
    void deleteQuestion_NotOwner_ThrowsException() {
        User differentUser = new User();
        differentUser.setId(2L);
        question.setUser(differentUser);

        when(questionRepository.findById(1L)).thenReturn(Optional.of(question));

        assertThatThrownBy(() -> questionService.deleteQuestion(1L, user))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessage("Access denied: Question does not belong to the user");
    }

    @Test
    void toggleQuestionPrivacy_Success() {
        when(questionRepository.findById(1L)).thenReturn(Optional.of(question));
        QuestionPrivacyResponse result = questionService.toggleQuestionPrivacy(1L, user);

        assertThat(result.newPrivacy()).isFalse(); // was true, now false
        verify(questionRepository, never()).save(any());
    }

    @Test
    void getQuestionByIdOrThrow_NotFound_ThrowsException() {
        when(questionRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> questionService.getQuestionByIdOrThrow(999L))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void isOwner_True() {
        when(questionRepository.findById(1L)).thenReturn(Optional.of(question));

        boolean result = questionService.isOwner(1L, user);

        assertThat(result).isTrue();
    }

    @Test
    void isOwner_False() {
        User differentUser = new User();
        differentUser.setId(2L);

        when(questionRepository.findById(1L)).thenReturn(Optional.of(question));

        boolean result = questionService.isOwner(1L, differentUser);

        assertThat(result).isFalse();
    }
    private QuestionRequest requestFrom(Question source) {
        QuestionRequest request = QuestionRequest.from(source);
        request.setVersion(source.getVersion());
        return request;
    }
}
