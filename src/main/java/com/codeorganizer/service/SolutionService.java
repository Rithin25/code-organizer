package com.codeorganizer.service;

import com.codeorganizer.entity.Comment;
import com.codeorganizer.entity.Question;
import com.codeorganizer.entity.Solution;
import com.codeorganizer.entity.User;
import com.codeorganizer.repository.CommentRepository;
import com.codeorganizer.repository.SolutionRepository;
import com.codeorganizer.repository.SolutionUpvoteRepository;
import com.codeorganizer.repository.QuestionRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Service
@Transactional
public class SolutionService {

    private final SolutionRepository solutionRepository;
    private final CommentRepository commentRepository;
    private final SolutionUpvoteRepository upvoteRepository;
    private final QuestionRepository questionRepository;

    @Autowired
    public SolutionService(SolutionRepository solutionRepository,
                           CommentRepository commentRepository,
                           SolutionUpvoteRepository upvoteRepository,
                           QuestionRepository questionRepository) {
        this.solutionRepository = solutionRepository;
        this.commentRepository = commentRepository;
        this.upvoteRepository = upvoteRepository;
        this.questionRepository = questionRepository;
    }

    @Transactional(readOnly = true)
    public Solution getSolutionWithComments(Long solutionId) {
        Solution solution = solutionRepository.findById(solutionId).orElseThrow();
        // Instead of manually setting comments, just trigger lazy loading
        // by accessing the comments collection
        if (solution.getComments() != null) {
            solution.getComments().size(); // This triggers lazy loading
            // Load replies for each comment
            for (Comment comment : solution.getComments()) {
                loadRepliesRecursively(comment);
            }
        }
        return solution;
    }

    private void loadRepliesRecursively(Comment comment) {
        // This will trigger lazy loading of replies
        if (comment.getReplies() != null) {
            comment.getReplies().size(); // Trigger lazy loading
            for (Comment reply : comment.getReplies()) {
                loadRepliesRecursively(reply);
            }
        }
    }

    @Transactional(readOnly = true)
    public Optional<Solution> getSolutionById(Long solutionId) {
        return solutionRepository.findById(solutionId);
    }

    @Transactional(readOnly = true)
    public Solution getSolutionByIdOrThrow(Long solutionId) {
        return solutionRepository.findById(solutionId)
                .orElseThrow(() -> new RuntimeException("Solution not found with id: " + solutionId));
    }

    @Transactional(readOnly = true)
    public Solution getSolutionByQuestion(Question question) {
        return question.getSolution();
    }

    public Solution createSolution(String description, String code, User user, Question question) {
        Solution solution = new Solution();
        solution.setDescription(description);
        solution.setCode(code);
        solution.setUser(user);
        solution.setQuestion(question);

        Solution savedSolution = solutionRepository.save(solution);

        // Link back to question
        if (question.getSolution() == null) {
            question.setSolution(savedSolution);
            questionRepository.save(question);
        }

        return savedSolution;
    }

    public Solution updateSolution(Long questionId, String description, String code, User user) {
        Question question = questionRepository.findById(questionId)
                .orElseThrow(() -> new RuntimeException("Question not found"));

        // Check if current user owns this question
        if (!question.getUser().getId().equals(user.getId())) {
            throw new RuntimeException("Access denied: Question does not belong to the user");
        }

        Solution solution = question.getSolution();

        if (solution == null) {
            return createSolution(description, code, user, question);
        } else {
            solution.setDescription(description);
            solution.setCode(code);
            return solutionRepository.save(solution);
        }
    }

    public void deleteSolution(Long questionId, User user) {
        Question question = questionRepository.findById(questionId)
                .orElseThrow(() -> new RuntimeException("Question not found"));

        // Only allow owner to delete solution
        if (!question.getUser().getId().equals(user.getId())) {
            throw new RuntimeException("Access denied: Question does not belong to the user");
        }

        Solution solution = question.getSolution();
        if (solution != null) {
            // Remove the relationship first
            question.setSolution(null);
            questionRepository.save(question);

            // Delete all comments associated with this solution
            List<Comment> comments = commentRepository.findBySolutionId(solution.getId());
            commentRepository.deleteAll(comments);

            // Delete all upvotes
            upvoteRepository.deleteBySolutionIdAndUserId(solution.getId(), user.getId());

            // Delete the solution
            solutionRepository.delete(solution);
        }
    }

    @Transactional(readOnly = true)
    public boolean isOwner(Long questionId, User user) {
        Question question = questionRepository.findById(questionId)
                .orElseThrow(() -> new RuntimeException("Question not found"));
        return question.getUser().getId().equals(user.getId());
    }

    @Transactional(readOnly = true)
    public boolean canUserAccessSolution(Long questionId, User user) {
        Question question = questionRepository.findById(questionId)
                .orElseThrow(() -> new RuntimeException("Question not found"));
        return question.isPublic() || question.getUser().getId().equals(user.getId());
    }

    @Transactional(readOnly = true)
    public long countUpvotes(Long solutionId) {
        return upvoteRepository.countBySolutionId(solutionId);
    }

    @Transactional(readOnly = true)
    public boolean hasUserUpvoted(Long solutionId, User user) {
        return upvoteRepository.findBySolutionIdAndUserId(solutionId, user.getId()).isPresent();
    }

    @Transactional(readOnly = true)
    public boolean exists(Long solutionId) {
        return solutionRepository.existsById(solutionId);
    }
}
