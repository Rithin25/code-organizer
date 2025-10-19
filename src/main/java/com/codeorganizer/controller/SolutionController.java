package com.codeorganizer.controller;

import com.codeorganizer.entity.Comment;
import com.codeorganizer.entity.Question;
import com.codeorganizer.entity.Solution;
import com.codeorganizer.entity.User;
import com.codeorganizer.entity.*;
import com.codeorganizer.service.*;
import com.codeorganizer.service.*;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.transaction.annotation.Transactional;
import java.util.Map;
import java.util.HashMap;

@Controller
public class SolutionController {

    private final SolutionService solutionService;
    private final CommentService commentService;
    private final UserService userService;
    private final QuestionService questionService;
    private final SolutionUpvoteService upvoteService;

    @Autowired
    public SolutionController(SolutionService solutionService,
                              CommentService commentService,
                              UserService userService,
                              QuestionService questionService,
                              SolutionUpvoteService upvoteService) {
        this.solutionService = solutionService;
        this.commentService = commentService;
        this.userService = userService;
        this.questionService = questionService;
        this.upvoteService = upvoteService;
    }

    /* ---------- VIEW SOLUTION PAGE ---------- */
    @GetMapping("/solution/{questionId}")
    public String viewSolution(@PathVariable Long questionId,
                               Model model,
                               OAuth2AuthenticationToken token,
                               HttpServletRequest request) {

        Question question = questionService.getQuestionByIdOrThrow(questionId);
        Solution solution = question.getSolution();

        if (solution != null) {
            solution = solutionService.getSolutionWithComments(solution.getId());
        } else {
            solution = new Solution();
            solution.setQuestion(question);
        }

        // Determine back URL based on referrer
        String referer = request.getHeader("Referer");
        String backUrl = "/questions"; // Default

        if (referer != null && referer.contains("/users/")) {
            // Extract username from referrer URL
            String[] parts = referer.split("/users/");
            if (parts.length > 1) {
                String userPart = parts[1].split("[/?]")[0]; // Get username before any query params
                backUrl = "/users/" + userPart;
            }
        }

        model.addAttribute("solution", solution);
        model.addAttribute("question", question);
        model.addAttribute("newComment", new Comment());
        model.addAttribute("backUrl", backUrl); // Add back URL to model

        String email = token.getPrincipal().getAttribute("email");
        User currentUser = userService.findByEmail(email).orElse(null);
        boolean isOwner = solutionService.isOwner(questionId, currentUser);

        // Check if current user has upvoted this solution
        boolean hasUpvoted = false;
        long upvoteCount = 0;
        if (solution.getId() != null) {
            upvoteCount = upvoteService.getUpvoteCount(solution.getId());
            if (currentUser != null) {
                hasUpvoted = upvoteService.hasUserUpvoted(solution.getId(), currentUser);
            }
        }

        model.addAttribute("isOwner", isOwner);
        model.addAttribute("currentUser", currentUser);
        model.addAttribute("user", currentUser);
        model.addAttribute("hasUpvoted", hasUpvoted);
        model.addAttribute("upvoteCount", upvoteCount);

        return "solution";
    }

    /* ---------- SAVE / UPDATE SOLUTION ---------- */
    @PostMapping("/solution/{questionId}/edit")
    public String editSolution(@PathVariable Long questionId,
                               @RequestParam("description") String description,
                               @RequestParam("code") String code,
                               OAuth2AuthenticationToken token,
                               HttpServletRequest request) {

        String email = token.getPrincipal().getAttribute("email");
        User user = userService.getUserByEmailOrThrow(email);

        try {
            solutionService.updateSolution(questionId, description, code, user);
        } catch (Exception e) {
            // Handle exception - could redirect with error
            System.err.println("Error updating solution: " + e.getMessage());
        }

        // Preserve the referrer for redirect
        String referer = request.getHeader("Referer");
        if (referer != null && referer.contains("/users/")) {
            return "redirect:/solution/" + questionId;
        }

        return "redirect:/solution/" + questionId;
    }

    /* ---------- ADD COMMENT - FIXED TO NOT REFRESH ---------- */
    @PostMapping("/solution/{questionId}/comment")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> addComment(@PathVariable Long questionId,
                                                          @RequestParam("content") String content,
                                                          @RequestParam(value="parentId", required=false) Long parentId,
                                                          OAuth2AuthenticationToken token) {
        try {
            Question question = questionService.getQuestionByIdOrThrow(questionId);
            Solution solution = question.getSolution();

            if (solution == null) {
                return ResponseEntity.badRequest().body(Map.of("success", false, "message", "Solution not found"));
            }

            User user = userService.getUserByEmailOrThrow(token.getPrincipal().getAttribute("email"));

            // Check if user has access to this solution
            if (!solutionService.canUserAccessSolution(questionId, user)) {
                return ResponseEntity.badRequest().body(Map.of("success", false, "message", "Access denied"));
            }

            Comment newComment;
            if (parentId != null) {
                newComment = commentService.createReply(content, user, solution, parentId);
            } else {
                newComment = commentService.createComment(content, user, solution);
            }

            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("message", "Comment added successfully");
            response.put("commentId", newComment.getId());
            response.put("username", user.getUsername());
            response.put("content", newComment.getContent());
            response.put("createdAt", newComment.getCreatedAt().toString());
            response.put("parentId", parentId);

            return ResponseEntity.ok(response);
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", "Error adding comment: " + e.getMessage()));
        }
    }

    /* ---------- DELETE COMMENT - NEW ---------- */
    @PostMapping("/solution/comment/{commentId}/delete")
    @ResponseBody
    @Transactional
    public ResponseEntity<Map<String, Object>> deleteComment(@PathVariable Long commentId,
                                                             OAuth2AuthenticationToken token) {
        try {
            User currentUser = userService.getUserByEmailOrThrow(token.getPrincipal().getAttribute("email"));
            commentService.deleteComment(commentId, currentUser);
            return ResponseEntity.ok(Map.of("success", true, "message", "Comment deleted successfully"));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", "Error deleting comment: " + e.getMessage()));
        }
    }

    /* ---------- TOGGLE UPVOTE (AJAX) - ONE VOTE PER USER ---------- */
    @PostMapping("/solution/{solutionId}/upvote")
    @ResponseBody
    @Transactional
    public ResponseEntity<Map<String, Object>> toggleUpvote(@PathVariable Long solutionId,
                                                            OAuth2AuthenticationToken token) {
        try {
            String email = token.getPrincipal().getAttribute("email");
            User currentUser = userService.getUserByEmailOrThrow(email);
            Solution solution = solutionService.getSolutionByIdOrThrow(solutionId);
            Question question = solution.getQuestion();

            if (!solutionService.canUserAccessSolution(question.getId(), currentUser)) {
                Map<String, Object> response = new HashMap<>();
                response.put("success", false);
                response.put("message", "Access denied");
                return ResponseEntity.badRequest().body(response);
            }

            boolean hasUpvoted = upvoteService.toggleUpvote(solutionId, currentUser);
            long upvoteCount = upvoteService.getUpvoteCount(solutionId);

            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("upvoteCount", upvoteCount);
            response.put("hasUpvoted", hasUpvoted);
            response.put("message", hasUpvoted ? "Upvote added" : "Upvote removed");

            return ResponseEntity.ok(response);
        } catch (Exception ex) {
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("message", "Error: " + ex.getMessage());
            return ResponseEntity.badRequest().body(response);
        }
    }

    /* ---------- DELETE SOLUTION ---------- */
    @PostMapping("/solution/{questionId}/delete")
    public String deleteSolution(@PathVariable Long questionId,
                                 OAuth2AuthenticationToken token) {
        String email = token.getPrincipal().getAttribute("email");
        User user = userService.getUserByEmailOrThrow(email);

        try {
            solutionService.deleteSolution(questionId, user);
        } catch (Exception e) {
            // Log error but continue to redirect
            System.err.println("Error deleting solution: " + e.getMessage());
        }

        return "redirect:/questions";
    }
}
