package com.codeorganizer.service;

import com.codeorganizer.dto.CommentActionResponse;
import com.codeorganizer.dto.CommentRequest;
import com.codeorganizer.entity.Comment;
import com.codeorganizer.entity.Question;
import com.codeorganizer.entity.Solution;
import com.codeorganizer.entity.User;
import com.codeorganizer.messaging.ActivityEventType;
import com.codeorganizer.repository.CommentRepository;
import com.codeorganizer.repository.QuestionRepository;
import com.codeorganizer.exception.AccessDeniedException;
import com.codeorganizer.exception.BusinessException;
import com.codeorganizer.exception.ResourceNotFoundException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Service
@Transactional
public class CommentService {

    public static final String DELETED_COMMENT_CONTENT = "This comment was deleted.";

    private final CommentRepository commentRepository;
    private final ActivityOutboxService activityOutboxService;
    private final QuestionRepository questionRepository;
    private final UserService userService;

    @Autowired
    public CommentService(CommentRepository commentRepository,
                          ActivityOutboxService activityOutboxService,
                          QuestionRepository questionRepository,
                          UserService userService) {
        this.commentRepository = commentRepository;
        this.activityOutboxService = activityOutboxService;
        this.questionRepository = questionRepository;
        this.userService = userService;
    }

    @Transactional(readOnly = true)
    public List<Comment> getCommentsBySolution(Long solutionId) {
        return commentRepository.findBySolutionIdAndParentIsNullOrderByCreatedAtAsc(solutionId);
    }

    @Transactional(readOnly = true)
    public List<Comment> getAllCommentsBySolution(Long solutionId) {
        return commentRepository.findBySolutionId(solutionId);
    }

    @Transactional(readOnly = true)
    public List<Comment> getCommentsByUser(String username) {
        return commentRepository.findByUserUsernameOrderByCreatedAtDesc(username);
    }

    @Transactional(readOnly = true)
    public List<Comment> getRepliesByParent(Long parentId) {
        return commentRepository.findByParentIdOrderByCreatedAtAsc(parentId);
    }

    @Transactional(readOnly = true)
    public long countCommentsBySolution(Long solutionId) {
        return commentRepository.countBySolutionId(solutionId);
    }

    @Transactional(readOnly = true)
    public List<Comment> getRecentCommentsBySolution(Long solutionId) {
        return commentRepository.findTop10BySolutionIdOrderByCreatedAtDesc(solutionId);
    }

    @Transactional(readOnly = true)
    public Optional<Comment> getCommentById(Long commentId) {
        return commentRepository.findById(commentId);
    }

    @Transactional(readOnly = true)
    public Comment getCommentByIdOrThrow(Long commentId) {
        return commentRepository.findById(commentId)
                .orElseThrow(() -> new ResourceNotFoundException("Comment", "id", commentId));
    }

    public CommentActionResponse addComment(Long questionId, CommentRequest request, String email) {
        Question question = questionRepository.findById(questionId)
                .orElseThrow(() -> new ResourceNotFoundException("Question", "id", questionId));
        Solution solution = question.getSolution();
        if (solution == null) {
            throw new ResourceNotFoundException("Solution", "questionId", questionId);
        }
        User user = userService.getUserByEmailOrThrow(email);
        if (!question.isPublic() && !question.getUser().getId().equals(user.getId())) {
            throw new AccessDeniedException("This question is private");
        }

        Comment saved = request.getParentId() == null
                ? createComment(request.getContent(), user, solution)
                : createReply(request.getContent(), user, solution, request.getParentId());
        return new CommentActionResponse(true, "Comment added successfully", saved.getId(),
                user.getUsername(), saved.getContent(), saved.getCreatedAt(), request.getParentId());
    }

    public Comment createComment(String content, User user, Solution solution) {
        validateComment(content, user, solution);
        Comment comment = new Comment();
        comment.setContent(content.trim());
        comment.setUser(user);
        comment.setSolution(solution);
        Comment savedComment = commentRepository.save(comment);
        activityOutboxService.enqueue(
                solution.getUser(), user, ActivityEventType.COMMENT_ADDED,
                solution.getQuestion(), solution, savedComment, null);
        return savedComment;
    }

    public Comment createReply(String content, User user, Solution solution, Long parentId) {
        validateComment(content, user, solution);
        if (parentId == null) {
            throw new BusinessException("Parent comment ID is required for a reply");
        }

        Comment parent = getCommentByIdOrThrow(parentId);
        if (parent.isDeleted()) {
            throw new BusinessException("Cannot reply to a deleted comment");
        }
        if (parent.getSolution() == null || parent.getSolution().getId() == null
                || !parent.getSolution().getId().equals(solution.getId())) {
            throw new BusinessException("Parent comment does not belong to this solution");
        }

        Comment reply = new Comment();
        reply.setContent(content.trim());
        reply.setUser(user);
        reply.setSolution(solution);
        reply.setParent(parent);

        Comment savedReply = commentRepository.save(reply);
        activityOutboxService.enqueue(
                parent.getUser(), user, ActivityEventType.COMMENT_REPLIED,
                solution.getQuestion(), solution, savedReply, parent);
        return savedReply;
    }

    public Comment updateComment(Long commentId, String content, User user) {
        Comment comment = getCommentByIdOrThrow(commentId);

        // Ensure the comment belongs to the current user
        if (!comment.getUser().getId().equals(user.getId())) {
            throw new AccessDeniedException("Comment does not belong to the current user");
        }

        if (comment.isDeleted()) {
            throw new BusinessException("Deleted comments cannot be edited");
        }

        if (content == null || content.isBlank()) {
            throw new BusinessException("Comment content cannot be empty");
        }
        comment.setContent(content.trim());
        return comment;
    }

    public void deleteComment(Long commentId, String email) {
        deleteComment(commentId, userService.getUserByEmailOrThrow(email));
    }

    public void deleteComment(Long commentId, User user) {
        Comment comment = getCommentByIdOrThrow(commentId);

        // Ensure the comment belongs to the current user
        if (!comment.getUser().getId().equals(user.getId())) {
            throw new AccessDeniedException("Comment does not belong to the current user");
        }

        if (comment.isDeleted()) {
            return;
        }

        comment.setDeleted(true);
        comment.setDeletedAt(LocalDateTime.now());
        comment.setContent(DELETED_COMMENT_CONTENT);
    }

    @Transactional(readOnly = true)
    public boolean isOwner(Long commentId, User user) {
        Optional<Comment> comment = commentRepository.findById(commentId);
        return user != null && comment.isPresent() && comment.get().getUser().getId().equals(user.getId());
    }

    @Transactional(readOnly = true)
    public boolean canUserAccessComment(Long commentId, User user) {
        Comment comment = getCommentByIdOrThrow(commentId);
        // User can access if they own the comment or if they can access the solution
        return comment.getUser().getId().equals(user.getId()) ||
                comment.getSolution().getQuestion().isPublic() ||
                comment.getSolution().getQuestion().getUser().getId().equals(user.getId());
    }

    public void deleteAllCommentsBySolution(Long solutionId) {
        List<Comment> comments = getAllCommentsBySolution(solutionId);
        commentRepository.deleteAll(comments);
    }

    private void validateComment(String content, User user, Solution solution) {
        if (content == null || content.isBlank()) {
            throw new BusinessException("Comment content cannot be empty");
        }
        if (user == null || solution == null || solution.getId() == null) {
            throw new BusinessException("User and persisted solution are required");
        }
    }

}
