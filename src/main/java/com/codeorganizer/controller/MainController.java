package com.codeorganizer.controller;

import com.codeorganizer.dto.RegistrationRequest;
import com.codeorganizer.exception.BusinessException;
import com.codeorganizer.exception.ConflictException;
import com.codeorganizer.service.UserService;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import jakarta.validation.Valid;

@Controller
public class MainController {

    private final UserService userService;

    public MainController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping("/")
    public String index() {
        return "index";
    }

    @GetMapping("/login")
    public String loginPage(@RequestParam(value = "error", required = false) String error, Model model) {
        if (error != null) {
            model.addAttribute("errorMsg", "Google authentication failed. Please try again.");
        }
        return "login";
    }

    @GetMapping("/register")
    public String registerPage(OAuth2AuthenticationToken token, Model model) {
        if (token == null) {
            return "redirect:/oauth2/authorization/google";
        }

        String email = token.getPrincipal().getAttribute("email");
        if (userService.isEmailRegistered(email)) {
            return "redirect:/home";
        }

        model.addAttribute("email", email);
        model.addAttribute("registration", new RegistrationRequest());
        return "register";
    }

    @PostMapping("/register")
    public String completeRegistration(@Valid @ModelAttribute("registration") RegistrationRequest request,
                                       BindingResult bindingResult,
                                       OAuth2AuthenticationToken token,
                                       Model model) {
        String email = token.getPrincipal().getAttribute("email");

        if (userService.isEmailRegistered(email)) {
            return "redirect:/home";
        }

        if (bindingResult.hasErrors()) {
            model.addAttribute("email", email);
            return "register";
        }

        try {
            userService.createUser(email, request.getUsername());
            return "redirect:/home";
        } catch (BusinessException | ConflictException ex) {
            model.addAttribute("email", email);
            model.addAttribute("errorMsg", ex.getMessage());
            return "register";
        }
    }

    @GetMapping("/home")
    public String home(OAuth2AuthenticationToken token) {
        return "forward:/questions";
    }


    @GetMapping("/dashboard")
    public String dashboard(OAuth2AuthenticationToken token) {
        return "redirect:/questions";
    }
}
