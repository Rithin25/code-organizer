package com.codeorganizer.service;

import com.codeorganizer.entity.Comment;
import com.codeorganizer.entity.Question;
import com.codeorganizer.entity.Solution;
import com.codeorganizer.entity.User;
import com.codeorganizer.messaging.ActivityEventType;
import com.codeorganizer.repository.CommentRepository;
import com.codeorganizer.exception.AccessDeniedException;
import com.codeorganizer.exception.BusinessException;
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

    @Mock
    private ActivityOutboxService activityOutboxService;

    @InjectMocks
    private CommentService commentService;

    private User user;
    private User solutionOwner;
    private Solution solution;
    private Comment comment;

    @BeforeEach
    void setUp() {
        user = new User();
        user.setId(1L);
        user.setUsername("testuser");

        solutionOwner = new User();
        solutionOwner.setId(2L);
        solutionOwner.setUsername("owner");

        solution = new Solution();
        solution.setId(1L);
        solution.setUser(solutionOwner);
        Question question = new Question();
        question.setId(10L);
        question.setTitle("Two Sum");
        solution.setQuestion(question);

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
        verify(activityOutboxService).enqueue(
                solutionOwner, user, ActivityEventType.COMMENT_ADDED,
                solution.getQuestion(), solution, comment, null);
    }

    @Test
    void createReply_Success() {
        Comment parentComment = new Comment();
        parentComment.setId(2L);
        parentComment.setSolution(solution);
        parentComment.setUser(solutionOwner);

        when(commentRepository.findById(2L)).thenReturn(Optional.of(parentComment));
        when(commentRepository.save(any(Comment.class))).thenReturn(comment);

        Comment result = commentService.createReply("Reply content", user, solution, 2L);

        assertThat(result).isNotNull();
        verify(commentRepository).save(any(Comment.class));
        verify(activityOutboxService).enqueue(
                solutionOwner, user, ActivityEventType.COMMENT_REPLIED,
                solution.getQuestion(), solution, comment, parentComment);
    }

    @Test
    void createReply_ParentFromDifferentSolution_ThrowsException() {
        Solution differentSolution = new Solution();
        differentSolution.setId(2L);
        Comment parentComment = new Comment();
        parentComment.setId(2L);
        parentComment.setSolution(differentSolution);
        when(commentRepository.findById(2L)).thenReturn(Optional.of(parentComment));

        assertThatThrownBy(() -> commentService.createReply("Reply", user, solution, 2L))
                .isInstanceOf(BusinessException.class)
                .hasMessage("Parent comment does not belong to this solution");

        verify(commentRepository, never()).save(any());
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
        Comment result = commentService.updateComment(1L, "Updated content", user);

        assertThat(result.getContent()).isEqualTo("Updated content");
        verify(commentRepository, never()).save(any());
    }

    @Test
    void updateComment_NotOwner_ThrowsException() {
        User differentUser = new User();
        differentUser.setId(2L);

        when(commentRepository.findById(1L)).thenReturn(Optional.of(comment));

        assertThatThrownBy(() -> commentService.updateComment(1L, "Updated", differentUser))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessage("Comment does not belong to the current user");
    }

    @Test
    void deleteComment_ReplacesContentAndKeepsEntity() {
        when(commentRepository.findById(1L)).thenReturn(Optional.of(comment));

        commentService.deleteComment(1L, user);

        assertThat(comment.isDeleted()).isTrue();
        assertThat(comment.getDeletedAt()).isNotNull();
        assertThat(comment.getContent()).isEqualTo(CommentService.DELETED_COMMENT_CONTENT);
        verify(commentRepository, never()).delete(any(Comment.class));
        verify(commentRepository, never()).save(any(Comment.class));
    }

    @Test
    void updateComment_WhenDeleted_ThrowsException() {
        comment.setDeleted(true);
        when(commentRepository.findById(1L)).thenReturn(Optional.of(comment));

        assertThatThrownBy(() -> commentService.updateComment(1L, "Updated", user))
                .isInstanceOf(BusinessException.class)
                .hasMessage("Deleted comments cannot be edited");
    }

    @Test
    void createReply_WhenParentDeleted_ThrowsException() {
        Comment deletedParent = new Comment();
        deletedParent.setId(2L);
        deletedParent.setDeleted(true);
        deletedParent.setSolution(solution);
        deletedParent.setUser(solutionOwner);
        when(commentRepository.findById(2L)).thenReturn(Optional.of(deletedParent));

        assertThatThrownBy(() -> commentService.createReply("Reply", user, solution, 2L))
                .isInstanceOf(BusinessException.class)
                .hasMessage("Cannot reply to a deleted comment");

        verify(commentRepository, never()).save(any(Comment.class));
    }

    @Test
    void deleteComment_NotOwner_ThrowsException() {
        User differentUser = new User();
        differentUser.setId(2L);

        when(commentRepository.findById(1L)).thenReturn(Optional.of(comment));

        assertThatThrownBy(() -> commentService.deleteComment(1L, differentUser))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessage("Comment does not belong to the current user");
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
