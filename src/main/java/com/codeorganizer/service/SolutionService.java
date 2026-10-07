package com.codeorganizer.service;

import com.codeorganizer.dto.QuestionResponse;
import com.codeorganizer.dto.SolutionRequest;
import com.codeorganizer.dto.SolutionResponse;
import com.codeorganizer.dto.SolutionViewResponse;
import com.codeorganizer.dto.UserProfileResponse;
import com.codeorganizer.entity.Comment;
import com.codeorganizer.entity.Question;
import com.codeorganizer.entity.Solution;
import com.codeorganizer.entity.User;
import com.codeorganizer.repository.CommentRepository;
import com.codeorganizer.repository.SolutionRepository;
import com.codeorganizer.repository.SolutionUpvoteRepository;
import com.codeorganizer.repository.QuestionRepository;
import com.codeorganizer.exception.AccessDeniedException;
import com.codeorganizer.exception.ResourceNotFoundException;
import com.codeorganizer.exception.ConflictException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.Objects;

@Service
@Transactional
public class SolutionService {

    private final SolutionRepository solutionRepository;
    private final CommentRepository commentRepository;
    private final SolutionUpvoteRepository upvoteRepository;
    private final QuestionRepository questionRepository;
    private final UserService userService;

    @Autowired
    public SolutionService(SolutionRepository solutionRepository,
                           CommentRepository commentRepository,
                           SolutionUpvoteRepository upvoteRepository,
                           QuestionRepository questionRepository,
                           UserService userService) {
        this.solutionRepository = solutionRepository;
        this.commentRepository = commentRepository;
        this.upvoteRepository = upvoteRepository;
        this.questionRepository = questionRepository;
        this.userService = userService;
    }

    @Transactional(readOnly = true)
    public SolutionViewResponse getSolutionView(Long questionId, String email) {
        User currentUser = userService.getUserByEmailOrThrow(email);
        Question question = questionRepository.findById(questionId)
                .orElseThrow(() -> new ResourceNotFoundException("Question", "id", questionId));
        if (!question.isPublic() && !question.getUser().getId().equals(currentUser.getId())) {
            throw new AccessDeniedException("This question is private");
        }

        Solution solution = question.getSolution();
        SolutionResponse solutionResponse = solution == null
                ? SolutionResponse.empty() : SolutionResponse.from(solution);
        boolean owner = question.getUser().getId().equals(currentUser.getId());
        boolean hasUpvoted = solution != null
                && upvoteRepository.findBySolutionIdAndUserId(solution.getId(), currentUser.getId()).isPresent();
        long upvoteCount = solution == null ? 0 : upvoteRepository.countBySolutionId(solution.getId());

        return new SolutionViewResponse(
                QuestionResponse.from(question), solutionResponse, UserProfileResponse.from(currentUser),
                owner, hasUpvoted, upvoteCount);
    }

    @Transactional(readOnly = true)
    public Solution getSolutionWithComments(Long solutionId) {
        Solution solution = getSolutionByIdOrThrow(solutionId);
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
                .orElseThrow(() -> new ResourceNotFoundException("Solution", "id", solutionId));
    }

    @Transactional(readOnly = true)
    public Solution getSolutionByQuestion(Question question) {
        return question.getSolution();
    }

    private Solution createSolution(String description, String code, User user, Question question) {
        Solution solution = new Solution();
        solution.setDescription(description);
        solution.setCode(code);
        solution.setUser(user);
        solution.setQuestion(question);

        Solution savedSolution = solutionRepository.save(solution);

        // Link back to question
        if (question.getSolution() == null) {
            question.setSolution(savedSolution);
        }

        return savedSolution;
    }

    public SolutionResponse updateSolution(Long questionId, SolutionRequest request, String email) {
        Solution solution = updateSolution(questionId, request.getDescription(), request.getCode(),
                request.getVersion(), userService.getUserByEmailOrThrow(email));
        return SolutionResponse.from(solution);
    }

    public Solution updateSolution(Long questionId, String description, String code,
                                   Long expectedVersion, User user) {
        Question question = questionRepository.findById(questionId)
                .orElseThrow(() -> new ResourceNotFoundException("Question", "id", questionId));

        // Check if current user owns this question
        if (!question.getUser().getId().equals(user.getId())) {
            throw new AccessDeniedException("Question does not belong to the current user");
        }

        Solution solution = question.getSolution();

        if (solution == null) {
            return createSolution(description, code, user, question);
        } else {
            if (!Objects.equals(solution.getVersion(), expectedVersion)) {
                throw new ConflictException("Solution was changed by another request. Refresh and try again.");
            }
            solution.setDescription(description);
            solution.setCode(code);
            return solution;
        }
    }

    public void deleteSolution(Long questionId, String email) {
        deleteSolution(questionId, userService.getUserByEmailOrThrow(email));
    }

    public void deleteSolution(Long questionId, User user) {
        Question question = questionRepository.findById(questionId)
                .orElseThrow(() -> new ResourceNotFoundException("Question", "id", questionId));

        // Only allow owner to delete solution
        if (!question.getUser().getId().equals(user.getId())) {
            throw new AccessDeniedException("Question does not belong to the current user");
        }

        Solution solution = question.getSolution();
        if (solution != null) {
            // Remove the relationship first
            question.setSolution(null);

            // Delete all comments associated with this solution
            List<Comment> comments = commentRepository.findBySolutionId(solution.getId());
            commentRepository.deleteAll(comments);

            // Delete all upvotes
            upvoteRepository.deleteBySolutionId(solution.getId());

            // Delete the solution
            solutionRepository.delete(solution);
        }
    }

    @Transactional(readOnly = true)
    public boolean isOwner(Long questionId, User user) {
        Question question = questionRepository.findById(questionId)
                .orElseThrow(() -> new ResourceNotFoundException("Question", "id", questionId));
        return user != null && question.getUser().getId().equals(user.getId());
    }

    @Transactional(readOnly = true)
    public boolean canUserAccessSolution(Long questionId, User user) {
        Question question = questionRepository.findById(questionId)
                .orElseThrow(() -> new ResourceNotFoundException("Question", "id", questionId));
        return question.isPublic() || (user != null && question.getUser().getId().equals(user.getId()));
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
