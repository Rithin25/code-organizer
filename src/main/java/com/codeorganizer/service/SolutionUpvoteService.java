package com.codeorganizer.service;

import com.codeorganizer.dto.UpvoteResponse;
import com.codeorganizer.entity.Question;
import com.codeorganizer.entity.Solution;
import com.codeorganizer.entity.SolutionUpvote;
import com.codeorganizer.entity.User;
import com.codeorganizer.messaging.ActivityEventType;
import com.codeorganizer.repository.SolutionUpvoteRepository;
import com.codeorganizer.repository.SolutionRepository;
import com.codeorganizer.exception.ConflictException;
import com.codeorganizer.exception.ResourceNotFoundException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Service
@Transactional
public class SolutionUpvoteService {

    private final SolutionUpvoteRepository upvoteRepository;
    private final SolutionRepository solutionRepository;
    private final ActivityOutboxService activityOutboxService;
    private final UserService userService;

    @Autowired
    public SolutionUpvoteService(SolutionUpvoteRepository upvoteRepository,
                                 SolutionRepository solutionRepository,
                                 ActivityOutboxService activityOutboxService,
                                 UserService userService) {
        this.upvoteRepository = upvoteRepository;
        this.solutionRepository = solutionRepository;
        this.activityOutboxService = activityOutboxService;
        this.userService = userService;
    }

    public UpvoteResponse toggleUpvote(Long solutionId, String email) {
        User user = userService.getUserByEmailOrThrow(email);
        Solution solution = solutionRepository.findById(solutionId)
                .orElseThrow(() -> new ResourceNotFoundException("Solution", "id", solutionId));
        Question question = solution.getQuestion();
        if (!question.isPublic() && !question.getUser().getId().equals(user.getId())) {
            throw new com.codeorganizer.exception.AccessDeniedException("This question is private");
        }
        boolean hasUpvoted = toggleUpvote(solutionId, user);
        long count = upvoteRepository.countBySolutionId(solutionId);
        return new UpvoteResponse(true, count, hasUpvoted,
                hasUpvoted ? "Upvote added" : "Upvote removed");
    }

    public boolean toggleUpvote(Long solutionId, User user) {
        Solution solution = solutionRepository.findById(solutionId)
                .orElseThrow(() -> new ResourceNotFoundException("Solution", "id", solutionId));

        Optional<SolutionUpvote> existingUpvote = upvoteRepository.findBySolutionIdAndUserId(solutionId, user.getId());

        if (existingUpvote.isPresent()) {
            // Remove upvote
            upvoteRepository.deleteBySolutionIdAndUserId(solutionId, user.getId());
            return false; // Upvote removed
        } else {
            // Add upvote
            SolutionUpvote upvote = new SolutionUpvote();
            upvote.setSolution(solution);
                upvote.setUser(user);
            try {
                upvoteRepository.saveAndFlush(upvote);
                enqueueUpvoteActivity(solution, user);
                return true; // Upvote added
            } catch (DataIntegrityViolationException ex) {
                throw new ConflictException("Upvote was already changed by another request", ex);
            }
        }
    }

    @Transactional(readOnly = true)
    public long getUpvoteCount(Long solutionId) {
        return upvoteRepository.countBySolutionId(solutionId);
    }

    @Transactional(readOnly = true)
    public boolean hasUserUpvoted(Long solutionId, User user) {
        return upvoteRepository.findBySolutionIdAndUserId(solutionId, user.getId()).isPresent();
    }

    public void removeUpvote(Long solutionId, User user) {
        upvoteRepository.deleteBySolutionIdAndUserId(solutionId, user.getId());
    }

    public void addUpvote(Long solutionId, User user) {
        Solution solution = solutionRepository.findById(solutionId)
                .orElseThrow(() -> new ResourceNotFoundException("Solution", "id", solutionId));

        // Check if upvote already exists
        if (upvoteRepository.findBySolutionIdAndUserId(solutionId, user.getId()).isPresent()) {
            throw new ConflictException("User has already upvoted this solution");
        }

        SolutionUpvote upvote = new SolutionUpvote();
        upvote.setSolution(solution);
        upvote.setUser(user);
        try {
            upvoteRepository.saveAndFlush(upvote);
            enqueueUpvoteActivity(solution, user);
        } catch (DataIntegrityViolationException ex) {
            throw new ConflictException("User has already upvoted this solution", ex);
        }
    }

    private void enqueueUpvoteActivity(Solution solution, User actor) {
        activityOutboxService.enqueue(
                solution.getUser(), actor, ActivityEventType.SOLUTION_UPVOTED,
                solution.getQuestion(), solution, null, null);
    }

}
