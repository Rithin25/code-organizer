package com.codeorganizer.controller;

import com.codeorganizer.dto.QuestionPrivacyResponse;
import com.codeorganizer.dto.QuestionRequest;
import com.codeorganizer.dto.QuestionResponse;
import com.codeorganizer.dto.UserProfileResponse;
import com.codeorganizer.service.QuestionService;
import com.codeorganizer.service.UserService;
import com.codeorganizer.exception.BusinessException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.ResponseEntity;
import java.util.List;
import java.util.Arrays;
import jakarta.validation.Valid;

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
        UserProfileResponse user = userService.getProfileByEmail(email);

        List<QuestionResponse> questions = questionService.getQuestionResponsesByUserWithFilters(
                email, search, difficulty, topics);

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
        UserProfileResponse user = userService.getProfileByEmail(email);
        model.addAttribute("question", new QuestionRequest());
        model.addAttribute("user", user);
        model.addAttribute("availableTopics", AVAILABLE_TOPICS);
        return "question-form";
    }

    @PostMapping("/questions")
    public String saveQuestion(@Valid @ModelAttribute("question") QuestionRequest request,
                               BindingResult bindingResult,
                               OAuth2AuthenticationToken token,
                               Model model) {

        String email = token.getPrincipal().getAttribute("email");
        UserProfileResponse user = userService.getProfileByEmail(email);

        if (bindingResult.hasErrors()) {
            populateQuestionForm(model, user);
            return "question-form";
        }

        try {
            questionService.createQuestion(request, email);
            return "redirect:/questions";
        } catch (BusinessException e) {
            populateQuestionForm(model, user);
            model.addAttribute("errorMsg", "Error saving question: " + e.getMessage());
            return "question-form";
        }
    }

    @GetMapping("/questions/{id}/edit")
    public String showEditForm(@PathVariable Long id, Model model, OAuth2AuthenticationToken token) {
        String email = token.getPrincipal().getAttribute("email");
        UserProfileResponse user = userService.getProfileByEmail(email);
        QuestionRequest question = questionService.getOwnedQuestionForEdit(id, email);

        model.addAttribute("question", question);
        model.addAttribute("user", user);
        model.addAttribute("availableTopics", AVAILABLE_TOPICS);
        return "question-form";
    }

    @PostMapping("/questions/{id}")
    public String updateQuestion(@PathVariable Long id,
                                 @Valid @ModelAttribute("question") QuestionRequest request,
                                 BindingResult bindingResult,
                                 OAuth2AuthenticationToken token,
                                 Model model) {

        String email = token.getPrincipal().getAttribute("email");
        UserProfileResponse user = userService.getProfileByEmail(email);

        request.setId(id);
        if (bindingResult.hasErrors()) {
            populateQuestionForm(model, user);
            return "question-form";
        }

        try {
            questionService.updateQuestion(id, request, email);
            return "redirect:/questions";
        } catch (BusinessException e) {
            populateQuestionForm(model, user);
            model.addAttribute("errorMsg", "Error updating question: " + e.getMessage());
            return "question-form";
        }
    }

    @PostMapping("/questions/{id}/togglePrivacy")
    public ResponseEntity<QuestionPrivacyResponse> togglePrivacy(@PathVariable Long id,
                                                             OAuth2AuthenticationToken token) {
        String email = token.getPrincipal().getAttribute("email");
        QuestionPrivacyResponse response = questionService.toggleQuestionPrivacy(id, email);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/questions/{id}/delete")
    public String deleteQuestion(@PathVariable Long id, OAuth2AuthenticationToken token) {
        String email = token.getPrincipal().getAttribute("email");
        questionService.deleteQuestion(id, email);

        return "redirect:/questions";
    }

    private void populateQuestionForm(Model model, UserProfileResponse user) {
        model.addAttribute("user", user);
        model.addAttribute("availableTopics", AVAILABLE_TOPICS);
    }
}
