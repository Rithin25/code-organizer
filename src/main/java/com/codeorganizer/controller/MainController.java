package com.codeorganizer.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
public class MainController {

    @GetMapping("/")
    public String index() {
        return "index";
    }

    @GetMapping("/login")
    public String loginPage(@RequestParam(value = "error", required = false) String error, Model model, HttpServletRequest request) {
        HttpSession session = request.getSession(true);
        session.setAttribute("redirect_uri", "/login");
        if (error != null) {
            if (error.equals("not_registered")) {
                model.addAttribute("errorMsg", "This Google account is not registered. Please sign up.");
            } else {
                model.addAttribute("errorMsg", "Unknown error occurred.");
            }
        }
        return "login";
    }

    @GetMapping("/register")
    public String registerPage(@RequestParam(value = "error", required = false) String error, Model model, HttpServletRequest request) {
        request.getSession().setAttribute("redirect_uri", "/register");
        if (error != null) {
            if (error.equals("already_registered")) {
                model.addAttribute("errorMsg", "This Google account is already registered.");
            } else {
                model.addAttribute("errorMsg", "Unknown error occurred.");
            }
        }
        return "register";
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