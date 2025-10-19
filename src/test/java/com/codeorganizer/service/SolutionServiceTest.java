package com.codeorganizer.service;

import com.codeorganizer.entity.Question;
import com.codeorganizer.entity.Solution;
import com.codeorganizer.entity.User;
import com.codeorganizer.repository.CommentRepository;
import com.codeorganizer.repository.QuestionRepository;
import com.codeorganizer.repository.SolutionRepository;
import com.codeorganizer.repository.SolutionUpvoteRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SolutionServiceTest {

    @Mock
    private SolutionRepository solutionRepository;

    @Mock
    private CommentRepository commentRepository;

    @Mock
    private SolutionUpvoteRepository upvoteRepository;

    @Mock
    private QuestionRepository questionRepository;

    @InjectMocks
    private SolutionService solutionService;

    private User user;
    private Question question;
    private Solution solution;

    @BeforeEach
    void setUp() {
        user = new User();
        user.setId(1L);
        user.setEmail("test@example.com");
        user.setUsername("testuser");

        question = new Question();
        question.setId(1L);
        question.setTitle("Test Question");
        question.setUser(user);
        question.setPublic(true);

        solution = new Solution();
        solution.setId(1L);
        solution.setDescription("Test solution");
        solution.setCode("System.out.println('Hello');");
        solution.setUser(user);
        solution.setQuestion(question);

        question.setSolution(solution);
    }

    @Test
    void createSolution_Success() {
        when(solutionRepository.save(any(Solution.class))).thenAnswer(invocation -> {
            Solution s = invocation.getArgument(0);
            s.setId(1L); // Set ID as if saved
            return s;
        });
        // Remove the questionRepository.save stubbing as it's not used in this test

        Solution result = solutionService.createSolution("Test description", "Test code", user, question);

        assertThat(result).isNotNull();
        assertThat(result.getDescription()).isEqualTo("Test description");
        assertThat(result.getCode()).isEqualTo("Test code");
        assertThat(result.getUser()).isEqualTo(user);
        verify(solutionRepository).save(any(Solution.class));
    }


    @Test
    void updateSolution_ExistingSolution_Success() {
        when(questionRepository.findById(1L)).thenReturn(Optional.of(question));
        when(solutionRepository.save(any(Solution.class))).thenReturn(solution);

        Solution result = solutionService.updateSolution(1L, "Updated description", "Updated code", user);

        assertThat(result.getDescription()).isEqualTo("Updated description");
        assertThat(result.getCode()).isEqualTo("Updated code");
        verify(solutionRepository).save(solution);
    }

    @Test
    void updateSolution_NewSolution_Success() {
        question.setSolution(null);
        when(questionRepository.findById(1L)).thenReturn(Optional.of(question));
        when(solutionRepository.save(any(Solution.class))).thenReturn(solution);
        when(questionRepository.save(any(Question.class))).thenReturn(question);

        Solution result = solutionService.updateSolution(1L, "New description", "New code", user);

        assertThat(result).isNotNull();
        verify(solutionRepository).save(any(Solution.class));
    }

    @Test
    void updateSolution_NotOwner_ThrowsException() {
        User differentUser = new User();
        differentUser.setId(2L);
        question.setUser(differentUser);

        when(questionRepository.findById(1L)).thenReturn(Optional.of(question));

        assertThatThrownBy(() -> solutionService.updateSolution(1L, "Updated", "Updated", user))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("Access denied: Question does not belong to the user");
    }

    @Test
    void deleteSolution_Success() {
        when(questionRepository.findById(1L)).thenReturn(Optional.of(question));
        when(commentRepository.findBySolutionId(1L)).thenReturn(java.util.Collections.emptyList());

        solutionService.deleteSolution(1L, user);

        verify(questionRepository).save(question);
        verify(solutionRepository).delete(solution);
    }

    @Test
    void isOwner_True() {
        when(questionRepository.findById(1L)).thenReturn(Optional.of(question));

        boolean result = solutionService.isOwner(1L, user);

        assertThat(result).isTrue();
    }

    @Test
    void isOwner_False() {
        User differentUser = new User();
        differentUser.setId(2L);

        when(questionRepository.findById(1L)).thenReturn(Optional.of(question));

        boolean result = solutionService.isOwner(1L, differentUser);

        assertThat(result).isFalse();
    }

    @Test
    void canUserAccessSolution_PublicQuestion_True() {
        User differentUser = new User();
        differentUser.setId(2L);
        question.setPublic(true);

        when(questionRepository.findById(1L)).thenReturn(Optional.of(question));

        boolean result = solutionService.canUserAccessSolution(1L, differentUser);

        assertThat(result).isTrue();
    }

    @Test
    void canUserAccessSolution_PrivateQuestion_Owner_True() {
        question.setPublic(false);

        when(questionRepository.findById(1L)).thenReturn(Optional.of(question));

        boolean result = solutionService.canUserAccessSolution(1L, user);

        assertThat(result).isTrue();
    }

    @Test
    void canUserAccessSolution_PrivateQuestion_NotOwner_False() {
        User differentUser = new User();
        differentUser.setId(2L);
        question.setPublic(false);

        when(questionRepository.findById(1L)).thenReturn(Optional.of(question));

        boolean result = solutionService.canUserAccessSolution(1L, differentUser);

        assertThat(result).isFalse();
    }
}
