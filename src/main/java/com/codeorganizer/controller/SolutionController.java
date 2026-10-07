package com.codeorganizer.controller;

import com.codeorganizer.dto.ActionResponse;
import com.codeorganizer.dto.CommentActionResponse;
import com.codeorganizer.dto.CommentRequest;
import com.codeorganizer.dto.SolutionRequest;
import com.codeorganizer.dto.SolutionViewResponse;
import com.codeorganizer.dto.UpvoteResponse;
import com.codeorganizer.service.CommentService;
import com.codeorganizer.service.SolutionService;
import com.codeorganizer.service.SolutionUpvoteService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.ResponseBody;

@Controller
public class SolutionController {

    private final SolutionService solutionService;
    private final CommentService commentService;
    private final SolutionUpvoteService upvoteService;

    public SolutionController(SolutionService solutionService,
                              CommentService commentService,
                              SolutionUpvoteService upvoteService) {
        this.solutionService = solutionService;
        this.commentService = commentService;
        this.upvoteService = upvoteService;
    }

    @GetMapping("/solution/{questionId}")
    public String viewSolution(@PathVariable Long questionId,
                               Model model,
                               OAuth2AuthenticationToken token,
                               HttpServletRequest request) {
        String email = token.getPrincipal().getAttribute("email");
        SolutionViewResponse view = solutionService.getSolutionView(questionId, email);

        String referer = request.getHeader("Referer");
        String backUrl = "/questions";
        if (referer != null && referer.contains("/users/")) {
            String[] parts = referer.split("/users/");
            if (parts.length > 1) {
                backUrl = "/users/" + parts[1].split("[/?]")[0];
            }
        }

        model.addAttribute("solution", view.solution());
        model.addAttribute("question", view.question());
        model.addAttribute("newComment", new CommentRequest());
        model.addAttribute("backUrl", backUrl);
        model.addAttribute("isOwner", view.owner());
        model.addAttribute("currentUser", view.currentUser());
        model.addAttribute("user", view.currentUser());
        model.addAttribute("hasUpvoted", view.hasUpvoted());
        model.addAttribute("upvoteCount", view.upvoteCount());
        return "solution";
    }

    @PostMapping("/solution/{questionId}/edit")
    public String editSolution(@PathVariable Long questionId,
                               @Valid @ModelAttribute SolutionRequest request,
                               OAuth2AuthenticationToken token) {
        String email = token.getPrincipal().getAttribute("email");
        solutionService.updateSolution(questionId, request, email);
        return "redirect:/solution/" + questionId;
    }

    @PostMapping("/solution/{questionId}/comment")
    @ResponseBody
    public ResponseEntity<CommentActionResponse> addComment(
            @PathVariable Long questionId,
            @Valid @ModelAttribute CommentRequest request,
            OAuth2AuthenticationToken token) {
        String email = token.getPrincipal().getAttribute("email");
        return ResponseEntity.ok(commentService.addComment(questionId, request, email));
    }

    @PostMapping("/solution/comment/{commentId}/delete")
    @ResponseBody
    public ResponseEntity<ActionResponse> deleteComment(
            @PathVariable Long commentId,
            OAuth2AuthenticationToken token) {
        String email = token.getPrincipal().getAttribute("email");
        commentService.deleteComment(commentId, email);
        return ResponseEntity.ok(new ActionResponse(true, "Comment deleted; replies preserved"));
    }

    @PostMapping("/solution/{solutionId}/upvote")
    @ResponseBody
    public ResponseEntity<UpvoteResponse> toggleUpvote(
            @PathVariable Long solutionId,
            OAuth2AuthenticationToken token) {
        String email = token.getPrincipal().getAttribute("email");
        return ResponseEntity.ok(upvoteService.toggleUpvote(solutionId, email));
    }

    @PostMapping("/solution/{questionId}/delete")
    public String deleteSolution(@PathVariable Long questionId,
                                 OAuth2AuthenticationToken token) {
        String email = token.getPrincipal().getAttribute("email");
        solutionService.deleteSolution(questionId, email);
        return "redirect:/questions";
    }
}
