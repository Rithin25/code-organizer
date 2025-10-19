package com.codeorganizer.service;

import com.codeorganizer.entity.Comment;
import com.codeorganizer.entity.Solution;
import com.codeorganizer.entity.User;
import com.codeorganizer.repository.CommentRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Service
@Transactional
public class CommentService {

    private final CommentRepository commentRepository;

    @Autowired
    public CommentService(CommentRepository commentRepository) {
        this.commentRepository = commentRepository;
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
                .orElseThrow(() -> new RuntimeException("Comment not found with id: " + commentId));
    }

    public Comment createComment(String content, User user, Solution solution) {
        Comment comment = new Comment();
        comment.setContent(content);
        comment.setUser(user);
        comment.setSolution(solution);
        return commentRepository.save(comment);
    }

    public Comment createReply(String content, User user, Solution solution, Long parentId) {
        Comment reply = new Comment();
        reply.setContent(content);
        reply.setUser(user);
        reply.setSolution(solution);

        if (parentId != null) {
            Comment parent = getCommentByIdOrThrow(parentId);
            reply.setParent(parent);
        }

        return commentRepository.save(reply);
    }

    public Comment updateComment(Long commentId, String content, User user) {
        Comment comment = getCommentByIdOrThrow(commentId);

        // Ensure the comment belongs to the current user
        if (!comment.getUser().getId().equals(user.getId())) {
            throw new RuntimeException("Access denied: Comment does not belong to the user");
        }

        comment.setContent(content);
        return commentRepository.save(comment);
    }

    public void deleteComment(Long commentId, User user) {
        Comment comment = getCommentByIdOrThrow(commentId);

        // Ensure the comment belongs to the current user
        if (!comment.getUser().getId().equals(user.getId())) {
            throw new RuntimeException("Access denied: Comment does not belong to the user");
        }

        // Delete comment and all its replies
        commentRepository.deleteCommentAndReplies(commentId);
    }

    @Transactional(readOnly = true)
    public boolean isOwner(Long commentId, User user) {
        Optional<Comment> comment = commentRepository.findById(commentId);
        return comment.isPresent() && comment.get().getUser().getId().equals(user.getId());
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
}
