package com.codeorganizer.controller;

import com.codeorganizer.entity.Question;
import com.codeorganizer.entity.User;
import com.codeorganizer.service.QuestionService;
import com.codeorganizer.service.UserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.ResponseEntity;
import org.springframework.http.HttpStatus;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

@Controller
public class QuestionController {

    private final QuestionService questionService;
    private final UserService userService;

    // Available topics (you can modify this list as needed)
    private final List<String> AVAILABLE_TOPICS = Arrays.asList(
            "Array", "String", "Hash Table", "Dynamic Programming", "Math",
            "Sorting", "Greedy", "Depth-First Search", "Binary Search", "Database",
            "Breadth-First Search", "Tree", "Matrix", "Two Pointers", "Binary Tree",
            "Bit Manipulation", "Heap", "Stack", "Graph", "Design",
            "Simulation", "Counting", "Backtracking", "Sliding Window", "Union Find",
            "Linked List", "Ordered Set", "Monotonic Stack", "Trie", "Recursion"
    );

    @Autowired
    public QuestionController(QuestionService questionService, UserService userService) {
        this.questionService = questionService;
        this.userService = userService;
    }

    @GetMapping("/questions")
    public String listQuestions(Model model, OAuth2AuthenticationToken token,
                                @RequestParam(required = false) String search,
                                @RequestParam(required = false) Integer difficulty,
                                @RequestParam(required = false) List<String> topics) {

        String email = token.getPrincipal().getAttribute("email");
        User user = userService.getUserByEmailOrThrow(email);

        List<Question> questions = questionService.getQuestionsByUserWithFilters(user, search, difficulty, topics);

        model.addAttribute("questions", questions);
        model.addAttribute("user", user);
        model.addAttribute("availableTopics", AVAILABLE_TOPICS);
        model.addAttribute("currentSearch", search);
        model.addAttribute("currentDifficulty", difficulty);
        model.addAttribute("currentTopics", topics);
        return "home";
    }

    @GetMapping("/questions/new")
    public String showCreateForm(Model model, OAuth2AuthenticationToken token) {
        String email = token.getPrincipal().getAttribute("email");
        User user = userService.getUserByEmailOrThrow(email);
        model.addAttribute("question", new Question());
        model.addAttribute("user", user);
        model.addAttribute("availableTopics", AVAILABLE_TOPICS);
        return "question-form";
    }

    @PostMapping("/questions")
    public String saveQuestion(@ModelAttribute Question question,
                               @RequestParam(value = "topics", required = false) List<String> selectedTopics,
                               @RequestParam(value = "public", required = false) String isPublicParam,
                               OAuth2AuthenticationToken token,
                               Model model) {

        String email = token.getPrincipal().getAttribute("email");
        User user = userService.findByEmail(email).orElse(null);
        if (user == null) {
            return "redirect:/login";
        }

        try {
            boolean isPublic = "true".equals(isPublicParam);
            questionService.createQuestion(question, selectedTopics, isPublic, user);
            return "redirect:/questions";
        } catch (Exception e) {
            model.addAttribute("user", user);
            model.addAttribute("question", question);
            model.addAttribute("availableTopics", AVAILABLE_TOPICS);
            model.addAttribute("errorMsg", "Error saving question: " + e.getMessage());
            return "question-form";
        }
    }

    @GetMapping("/questions/{id}/edit")
    public String showEditForm(@PathVariable Long id, Model model, OAuth2AuthenticationToken token) {
        String email = token.getPrincipal().getAttribute("email");
        User user = userService.getUserByEmailOrThrow(email);
        Question question = questionService.getQuestionByIdOrThrow(id);

        // Ensure the question belongs to the current user
        if (!questionService.isOwner(id, user)) {
            return "redirect:/questions";
        }

        model.addAttribute("question", question);
        model.addAttribute("user", user);
        model.addAttribute("availableTopics", AVAILABLE_TOPICS);
        return "question-form";
    }

    @PostMapping("/questions/{id}")
    public String updateQuestion(@PathVariable Long id,
                                 @ModelAttribute Question question,
                                 @RequestParam(value = "topics", required = false) List<String> selectedTopics,
                                 @RequestParam(value = "public", required = false) String isPublicParam,
                                 OAuth2AuthenticationToken token,
                                 Model model) {

        String email = token.getPrincipal().getAttribute("email");
        User user = userService.getUserByEmailOrThrow(email);

        try {
            boolean isPublic = "true".equals(isPublicParam);
            questionService.updateQuestion(id, question, selectedTopics, isPublic, user);
            return "redirect:/questions";
        } catch (Exception e) {
            model.addAttribute("user", user);
            model.addAttribute("question", question);
            model.addAttribute("availableTopics", AVAILABLE_TOPICS);
            model.addAttribute("errorMsg", "Error updating question: " + e.getMessage());
            return "question-form";
        }
    }

    @PostMapping("/questions/{id}/togglePrivacy")
    public ResponseEntity<Map<String, Object>> togglePrivacy(@PathVariable Long id,
                                                             OAuth2AuthenticationToken token,
                                                             HttpServletRequest request) {
        try {
            String email = token.getPrincipal().getAttribute("email");
            User user = userService.getUserByEmailOrThrow(email);

            Question question = questionService.toggleQuestionPrivacy(id, user);

            // Return JSON response for AJAX
            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("newPrivacy", question.isPublic());
            response.put("message", question.isPublic() ?
                    "Question made public successfully!" :
                    "Question made private successfully!");
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            // Log the error
            System.err.println("Error toggling privacy: " + e.getMessage());
            // Return error response
            Map<String, Object> errorResponse = new HashMap<>();
            errorResponse.put("success", false);
            errorResponse.put("error", "Failed to update privacy: " + e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(errorResponse);
        }
    }

    @PostMapping("/questions/{id}/delete")
    public String deleteQuestion(@PathVariable Long id, OAuth2AuthenticationToken token) {
        String email = token.getPrincipal().getAttribute("email");
        User user = userService.getUserByEmailOrThrow(email);

        try {
            questionService.deleteQuestion(id, user);
        } catch (Exception e) {
            // Log error but continue to redirect
            System.err.println("Error deleting question: " + e.getMessage());
        }

        return "redirect:/questions";
    }
}
