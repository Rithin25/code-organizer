package com.codeorganizer.controller;

import com.codeorganizer.dto.QuestionResponse;
import com.codeorganizer.dto.UserProfileResponse;
import com.codeorganizer.service.UserService;
import com.codeorganizer.service.QuestionService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import java.util.*;
import java.util.stream.Collectors;

@Controller
public class UserProfileController {

    private final UserService userService;
    private final QuestionService questionService;

    // Available topics (same as in QuestionController)
    private final List<String> AVAILABLE_TOPICS = Arrays.asList(
            "Array", "String", "Hash Table", "Dynamic Programming", "Math",
            "Sorting", "Greedy", "Depth-First Search", "Binary Search", "Database",
            "Breadth-First Search", "Tree", "Matrix", "Two Pointers", "Binary Tree",
            "Bit Manipulation", "Heap", "Stack", "Graph", "Design",
            "Simulation", "Counting", "Backtracking", "Sliding Window", "Union Find",
            "Linked List", "Ordered Set", "Monotonic Stack", "Trie", "Recursion"
    );

    @Autowired
    public UserProfileController(UserService userService, QuestionService questionService) {
        this.userService = userService;
        this.questionService = questionService;
    }

    @GetMapping("/users/{username}")
    public String viewUserProfile(@PathVariable String username,
                                  Model model,
                                  OAuth2AuthenticationToken token,
                                  @RequestParam(required = false) String search,
                                  @RequestParam(required = false) Integer difficulty,
                                  @RequestParam(required = false) List<String> topics) {

        // Get current user using service
        String currentUserEmail = token.getPrincipal().getAttribute("email");
        UserProfileResponse currentUser = userService.getProfileByEmail(currentUserEmail);

        // Get profile user using service
        UserProfileResponse profileUser = userService.getProfileByUsername(username);

        // Get ALL public questions for statistics (unfiltered) using service
        List<QuestionResponse> allPublicQuestions = questionService.getPublicQuestionResponsesByUserId(profileUser.id());

        // Get filtered public questions for display using service
        List<QuestionResponse> filteredPublicQuestions = getFilteredPublicQuestions(allPublicQuestions, search, difficulty, topics);

        // Calculate statistics based on ALL public questions (not filtered ones)
        long solutionCount = allPublicQuestions.stream()
                .filter(QuestionResponse::hasSolution)
                .count();

        // Get popular topics from ALL public questions (not filtered)
        List<String> popularTopics = getPopularTopics(allPublicQuestions);

        // Calculate difficulty breakdown from ALL public questions
        Map<Integer, Long> difficultyBreakdown = allPublicQuestions.stream()
                .filter(q -> q.difficulty() != null)
                .collect(Collectors.groupingBy(QuestionResponse::difficulty, Collectors.counting()));

        // Add attributes to model
        model.addAttribute("profileUser", profileUser);
        model.addAttribute("currentUser", currentUser);
        model.addAttribute("publicQuestions", filteredPublicQuestions); // Filtered for display
        model.addAttribute("allPublicQuestions", allPublicQuestions); // All questions for stats
        model.addAttribute("allPublicQuestionsCount", allPublicQuestions.size()); // Total count for stats
        model.addAttribute("solutionCount", solutionCount);
        model.addAttribute("popularTopics", popularTopics);
        model.addAttribute("difficultyBreakdown", difficultyBreakdown);
        model.addAttribute("availableTopics", AVAILABLE_TOPICS);
        model.addAttribute("currentSearch", search);
        model.addAttribute("currentDifficulty", difficulty);
        model.addAttribute("currentTopics", topics);

        return "user-profile";
    }

    private List<QuestionResponse> getFilteredPublicQuestions(List<QuestionResponse> allQuestions, String search, Integer difficulty, List<String> topics) {
        return allQuestions.stream()
                .filter(question -> {
                    // Apply search filter
                    if (search != null && !search.trim().isEmpty()) {
                        return question.title().toLowerCase().contains(search.toLowerCase());
                    }
                    return true;
                })
                .filter(question -> {
                    // Apply difficulty filter
                    if (difficulty != null) {
                        return Objects.equals(question.difficulty(), difficulty);
                    }
                    return true;
                })
                .filter(question -> {
                    // Apply topics filter
                    if (topics != null && !topics.isEmpty()) {
                        List<String> questionTopics = question.topics();
                        if (questionTopics == null || questionTopics.isEmpty()) {
                            return false;
                        }
                        // Check if question has any of the selected topics
                        return questionTopics.stream().anyMatch(topics::contains);
                    }
                    return true;
                })
                .collect(Collectors.toList());
    }

    private List<String> getPopularTopics(List<QuestionResponse> questions) {
        Map<String, Long> topicCounts = questions.stream()
                .filter(q -> q.topics() != null && !q.topics().isEmpty())
                .flatMap(q -> q.topics().stream())
                .collect(Collectors.groupingBy(
                        topic -> topic,
                        Collectors.counting()
                ));

        return topicCounts.entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed())
                .limit(10) // Top 10 topics
                .map(Map.Entry::getKey)
                .collect(Collectors.toList());
    }
}
