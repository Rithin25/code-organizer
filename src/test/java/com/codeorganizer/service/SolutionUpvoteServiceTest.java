package com.codeorganizer.service;

import com.codeorganizer.entity.Solution;
import com.codeorganizer.entity.SolutionUpvote;
import com.codeorganizer.entity.User;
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
class SolutionUpvoteServiceTest {

    @Mock
    private SolutionUpvoteRepository upvoteRepository;

    @Mock
    private SolutionRepository solutionRepository;

    @InjectMocks
    private SolutionUpvoteService upvoteService;

    private User user;
    private Solution solution;
    private SolutionUpvote upvote;

    @BeforeEach
    void setUp() {
        user = new User();
        user.setId(1L);
        user.setUsername("testuser");

        solution = new Solution();
        solution.setId(1L);

        upvote = new SolutionUpvote();
        upvote.setId(1L);
        upvote.setUser(user);
        upvote.setSolution(solution);
    }

    @Test
    void toggleUpvote_AddUpvote_Success() {
        when(solutionRepository.findById(1L)).thenReturn(Optional.of(solution));
        when(upvoteRepository.findBySolutionIdAndUserId(1L, 1L)).thenReturn(Optional.empty());
        when(upvoteRepository.save(any(SolutionUpvote.class))).thenReturn(upvote);

        boolean result = upvoteService.toggleUpvote(1L, user);

        assertThat(result).isTrue();
        verify(upvoteRepository).save(any(SolutionUpvote.class));
    }

    @Test
    void toggleUpvote_RemoveUpvote_Success() {
        when(solutionRepository.findById(1L)).thenReturn(Optional.of(solution));
        when(upvoteRepository.findBySolutionIdAndUserId(1L, 1L)).thenReturn(Optional.of(upvote));

        boolean result = upvoteService.toggleUpvote(1L, user);

        assertThat(result).isFalse();
        verify(upvoteRepository).deleteBySolutionIdAndUserId(1L, 1L);
    }

    @Test
    void toggleUpvote_SolutionNotFound_ThrowsException() {
        when(solutionRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> upvoteService.toggleUpvote(999L, user))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("Solution not found");
    }

    @Test
    void getUpvoteCount_Success() {
        when(upvoteRepository.countBySolutionId(1L)).thenReturn(5L);

        long count = upvoteService.getUpvoteCount(1L);

        assertThat(count).isEqualTo(5L);
    }

    @Test
    void hasUserUpvoted_True() {
        when(upvoteRepository.findBySolutionIdAndUserId(1L, 1L)).thenReturn(Optional.of(upvote));

        boolean result = upvoteService.hasUserUpvoted(1L, user);

        assertThat(result).isTrue();
    }

    @Test
    void hasUserUpvoted_False() {
        when(upvoteRepository.findBySolutionIdAndUserId(1L, 1L)).thenReturn(Optional.empty());

        boolean result = upvoteService.hasUserUpvoted(1L, user);

        assertThat(result).isFalse();
    }

    @Test
    void addUpvote_Success() {
        when(solutionRepository.findById(1L)).thenReturn(Optional.of(solution));
        when(upvoteRepository.findBySolutionIdAndUserId(1L, 1L)).thenReturn(Optional.empty());
        when(upvoteRepository.save(any(SolutionUpvote.class))).thenReturn(upvote);

        upvoteService.addUpvote(1L, user);

        verify(upvoteRepository).save(any(SolutionUpvote.class));
    }

    @Test
    void addUpvote_AlreadyUpvoted_ThrowsException() {
        when(solutionRepository.findById(1L)).thenReturn(Optional.of(solution));
        when(upvoteRepository.findBySolutionIdAndUserId(1L, 1L)).thenReturn(Optional.of(upvote));

        assertThatThrownBy(() -> upvoteService.addUpvote(1L, user))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("User has already upvoted this solution");
    }

    @Test
    void removeUpvote_Success() {
        upvoteService.removeUpvote(1L, user);

        verify(upvoteRepository).deleteBySolutionIdAndUserId(1L, 1L);
    }
}
