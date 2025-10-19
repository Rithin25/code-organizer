package com.codeorganizer.service;

import com.codeorganizer.entity.Solution;
import com.codeorganizer.entity.SolutionUpvote;
import com.codeorganizer.entity.User;
import com.codeorganizer.repository.SolutionUpvoteRepository;
import com.codeorganizer.repository.SolutionRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Service
@Transactional
public class SolutionUpvoteService {

    private final SolutionUpvoteRepository upvoteRepository;
    private final SolutionRepository solutionRepository;

    @Autowired
    public SolutionUpvoteService(SolutionUpvoteRepository upvoteRepository,
                                 SolutionRepository solutionRepository) {
        this.upvoteRepository = upvoteRepository;
        this.solutionRepository = solutionRepository;
    }

    public boolean toggleUpvote(Long solutionId, User user) {
        Solution solution = solutionRepository.findById(solutionId)
                .orElseThrow(() -> new RuntimeException("Solution not found"));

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
            upvoteRepository.save(upvote);
            return true; // Upvote added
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
                .orElseThrow(() -> new RuntimeException("Solution not found"));

        // Check if upvote already exists
        if (upvoteRepository.findBySolutionIdAndUserId(solutionId, user.getId()).isPresent()) {
            throw new RuntimeException("User has already upvoted this solution");
        }

        SolutionUpvote upvote = new SolutionUpvote();
        upvote.setSolution(solution);
        upvote.setUser(user);
        upvoteRepository.save(upvote);
    }
}
