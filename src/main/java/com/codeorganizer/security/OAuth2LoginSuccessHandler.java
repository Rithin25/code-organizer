package com.codeorganizer.security;

import com.codeorganizer.entity.User;
import com.codeorganizer.service.UserService;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.Map;
import java.util.Optional;

@Component
public class OAuth2LoginSuccessHandler implements AuthenticationSuccessHandler {

    private final UserService userService;

    @Autowired
    public OAuth2LoginSuccessHandler(UserService userService) {
        this.userService = userService;
    }

    @Override
    public void onAuthenticationSuccess(HttpServletRequest request, HttpServletResponse response,
                                        Authentication authentication) throws IOException {

        OAuth2AuthenticationToken token = (OAuth2AuthenticationToken) authentication;
        OAuth2User oauthUser = token.getPrincipal();
        String email = oauthUser.getAttribute("email");

        Optional<User> existingUser = userService.findByEmail(email);

        System.out.println("Existing user? " + existingUser.isPresent());
        System.out.println("Email: " + email);
        System.out.println("OAuth Session ID: " + request.getSession().getId());

        // Identify if user came from /login or /register
        String redirectSource = (String) request.getSession().getAttribute("redirect_uri");
        request.getSession().removeAttribute("redirect_uri");

        if ("/register".equals(redirectSource)) {
            if (existingUser.isPresent()) {
                // User already exists - show error
                response.sendRedirect("/register?error=already_registered");
            } else {
                String pendingUsername = getPendingUsername(request);
                if (pendingUsername == null || pendingUsername.trim().isEmpty()) {
                    System.out.println("No pending username found in any location");
                    response.sendRedirect("/register?error=missing_username");
                    return;
                }

                System.out.println("Found pending username: " + pendingUsername);
                // Synchronized block to prevent race conditions during user creation
                synchronized(this) {
                    // Final check for username availability using service
                    if (!userService.isUsernameAvailable(pendingUsername)) {
                        request.getSession().removeAttribute("pendingUsername");
                        System.out.println("Username conflict detected: " + pendingUsername + " is now taken");
                        response.sendRedirect("/register?error=username_taken&retry=true");
                        return;
                    }

                    try {
                        // Register new user with chosen username using service
                        userService.createUser(email, pendingUsername);
                        // Clean up session
                        request.getSession().removeAttribute("pendingUsername");
                        request.getSession().removeAttribute("pendingUsernameTimestamp");
                        System.out.println("New user registered with username: " + pendingUsername);
                        response.sendRedirect("/home");
                    } catch (Exception e) {
                        System.out.println("Error saving user: " + e.getMessage());
                        e.printStackTrace();
                        response.sendRedirect("/register?error=registration_failed");
                    }
                }
            }
        } else if ("/login".equals(redirectSource)) {
            if (existingUser.isPresent()) {
                // Login success
                response.sendRedirect("/home");
            } else {
                // User not registered
                response.sendRedirect("/login?error=not_registered");
            }
        } else {
            // Fallback - unknown source
            response.sendRedirect("/?error=unknown_source");
        }
    }

    /**
     * Get pending username from multiple sources with fallback mechanisms
     */
    private String getPendingUsername(HttpServletRequest request) {
        String pendingUsername = null;

        // Method 1: Get from session
        pendingUsername = (String) request.getSession().getAttribute("pendingUsername");
        if (pendingUsername != null && !pendingUsername.trim().isEmpty()) {
            System.out.println("Found username in session: " + pendingUsername);
            return pendingUsername.trim();
        }

        // Method 2: Get from OAuth state parameter (URL encoded JSON)
        String state = request.getParameter("state");
        if (state != null && !state.trim().isEmpty()) {
            try {
                ObjectMapper mapper = new ObjectMapper();
                Map<String, Object> stateData = mapper.readValue(java.net.URLDecoder.decode(state, "UTF-8"), Map.class);
                pendingUsername = (String) stateData.get("pendingUsername");
                if (pendingUsername != null && !pendingUsername.trim().isEmpty()) {
                    System.out.println("Found username in OAuth state: " + pendingUsername);
                    return pendingUsername.trim();
                }
            } catch (Exception e) {
                System.out.println("Could not parse OAuth state parameter: " + e.getMessage());
            }
        }

        // Method 3: Check if passed as direct parameter (fallback)
        pendingUsername = request.getParameter("pendingUsername");
        if (pendingUsername != null && !pendingUsername.trim().isEmpty()) {
            System.out.println("Found username in request parameter: " + pendingUsername);
            return pendingUsername.trim();
        }

        System.out.println("No pending username found in any location");
        return null;
    }
}
