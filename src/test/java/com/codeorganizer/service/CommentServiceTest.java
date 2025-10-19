package com.codeorganizer.service;

import com.codeorganizer.entity.Comment;
import com.codeorganizer.entity.Solution;
import com.codeorganizer.entity.User;
import com.codeorganizer.repository.CommentRepository;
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
class CommentServiceTest {

    @Mock
    private CommentRepository commentRepository;

    @InjectMocks
    private CommentService commentService;

    private User user;
    private Solution solution;
    private Comment comment;

    @BeforeEach
    void setUp() {
        user = new User();
        user.setId(1L);
        user.setUsername("testuser");

        solution = new Solution();
        solution.setId(1L);

        comment = new Comment();
        comment.setId(1L);
        comment.setContent("Test comment");
        comment.setUser(user);
        comment.setSolution(solution);
    }

    @Test
    void createComment_Success() {
        when(commentRepository.save(any(Comment.class))).thenReturn(comment);

        Comment result = commentService.createComment("Test comment", user, solution);

        assertThat(result).isNotNull();
        assertThat(result.getContent()).isEqualTo("Test comment");
        assertThat(result.getUser()).isEqualTo(user);
        assertThat(result.getSolution()).isEqualTo(solution);
        verify(commentRepository).save(any(Comment.class));
    }

    @Test
    void createReply_Success() {
        Comment parentComment = new Comment();
        parentComment.setId(2L);

        when(commentRepository.findById(2L)).thenReturn(Optional.of(parentComment));
        when(commentRepository.save(any(Comment.class))).thenReturn(comment);

        Comment result = commentService.createReply("Reply content", user, solution, 2L);

        assertThat(result).isNotNull();
        verify(commentRepository).save(any(Comment.class));
    }

    @Test
    void getCommentsBySolution_Success() {
        List<Comment> comments = Arrays.asList(comment);
        when(commentRepository.findBySolutionIdAndParentIsNullOrderByCreatedAtAsc(1L))
                .thenReturn(comments);

        List<Comment> result = commentService.getCommentsBySolution(1L);

        assertThat(result).hasSize(1);
        assertThat(result.get(0)).isEqualTo(comment);
    }

    @Test
    void updateComment_Success() {
        when(commentRepository.findById(1L)).thenReturn(Optional.of(comment));
        when(commentRepository.save(any(Comment.class))).thenReturn(comment);

        Comment result = commentService.updateComment(1L, "Updated content", user);

        assertThat(result.getContent()).isEqualTo("Updated content");
        verify(commentRepository).save(comment);
    }

    @Test
    void updateComment_NotOwner_ThrowsException() {
        User differentUser = new User();
        differentUser.setId(2L);

        when(commentRepository.findById(1L)).thenReturn(Optional.of(comment));

        assertThatThrownBy(() -> commentService.updateComment(1L, "Updated", differentUser))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("Access denied: Comment does not belong to the user");
    }

    @Test
    void deleteComment_Success() {
        when(commentRepository.findById(1L)).thenReturn(Optional.of(comment));

        commentService.deleteComment(1L, user);

        verify(commentRepository).deleteCommentAndReplies(1L);
    }

    @Test
    void deleteComment_NotOwner_ThrowsException() {
        User differentUser = new User();
        differentUser.setId(2L);

        when(commentRepository.findById(1L)).thenReturn(Optional.of(comment));

        assertThatThrownBy(() -> commentService.deleteComment(1L, differentUser))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("Access denied: Comment does not belong to the user");
    }

    @Test
    void isOwner_True() {
        when(commentRepository.findById(1L)).thenReturn(Optional.of(comment));

        boolean result = commentService.isOwner(1L, user);

        assertThat(result).isTrue();
    }

    @Test
    void isOwner_False() {
        User differentUser = new User();
        differentUser.setId(2L);

        when(commentRepository.findById(1L)).thenReturn(Optional.of(comment));

        boolean result = commentService.isOwner(1L, differentUser);

        assertThat(result).isFalse();
    }

    @Test
    void countCommentsBySolution_Success() {
        when(commentRepository.countBySolutionId(1L)).thenReturn(5L);

        long count = commentService.countCommentsBySolution(1L);

        assertThat(count).isEqualTo(5L);
    }
}
