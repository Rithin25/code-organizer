package com.codeorganizer.security;

import com.codeorganizer.entity.User;
import com.codeorganizer.service.UserService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.user.OAuth2User;

import java.util.Optional;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OAuth2LoginSuccessHandlerTest {

    @Mock
    private UserService userService;

    @Mock
    private HttpServletRequest request;

    @Mock
    private HttpServletResponse response;

    @Mock
    private OAuth2AuthenticationToken authentication;

    @Mock
    private OAuth2User oauthUser;

    @Mock
    private HttpSession session;

    @InjectMocks
    private OAuth2LoginSuccessHandler successHandler;

    private User testUser;

    @BeforeEach
    void setUp() {
        testUser = new User();
        testUser.setId(1L);
        testUser.setEmail("test@example.com");
        testUser.setUsername("testuser");

        when(authentication.getPrincipal()).thenReturn(oauthUser);
        when(oauthUser.getAttribute("email")).thenReturn("test@example.com");
        when(request.getSession()).thenReturn(session);
        when(session.getId()).thenReturn("session123");
    }

    @Test
    void onAuthenticationSuccess_ExistingUser_Login_Success() throws Exception {
        when(session.getAttribute("redirect_uri")).thenReturn("/login");
        when(userService.findByEmail("test@example.com")).thenReturn(Optional.of(testUser));

        successHandler.onAuthenticationSuccess(request, response, authentication);

        verify(response).sendRedirect("/home");
        verify(session).removeAttribute("redirect_uri");
    }

    @Test
    void onAuthenticationSuccess_NonExistingUser_Login_Redirects() throws Exception {
        when(session.getAttribute("redirect_uri")).thenReturn("/login");
        when(userService.findByEmail("test@example.com")).thenReturn(Optional.empty());

        successHandler.onAuthenticationSuccess(request, response, authentication);

        verify(response).sendRedirect("/login?error=not_registered");
    }

    @Test
    void onAuthenticationSuccess_NewUser_Register_Success() throws Exception {
        when(session.getAttribute("redirect_uri")).thenReturn("/register");
        when(session.getAttribute("pendingUsername")).thenReturn("newuser");
        when(userService.findByEmail("test@example.com")).thenReturn(Optional.empty());
        when(userService.isUsernameAvailable("newuser")).thenReturn(true);
        when(userService.createUser("test@example.com", "newuser")).thenReturn(testUser);

        successHandler.onAuthenticationSuccess(request, response, authentication);

        verify(userService).createUser("test@example.com", "newuser");
        verify(response).sendRedirect("/home");
        verify(session).removeAttribute("pendingUsername");
        verify(session).removeAttribute("pendingUsernameTimestamp");
    }

    @Test
    void onAuthenticationSuccess_ExistingUser_Register_ShowsError() throws Exception {
        when(session.getAttribute("redirect_uri")).thenReturn("/register");
        when(userService.findByEmail("test@example.com")).thenReturn(Optional.of(testUser));

        successHandler.onAuthenticationSuccess(request, response, authentication);

        verify(response).sendRedirect("/register?error=already_registered");
    }

    @Test
    void onAuthenticationSuccess_Register_NoPendingUsername() throws Exception {
        when(session.getAttribute("redirect_uri")).thenReturn("/register");
        when(session.getAttribute("pendingUsername")).thenReturn(null);
        when(userService.findByEmail("test@example.com")).thenReturn(Optional.empty());

        successHandler.onAuthenticationSuccess(request, response, authentication);

        verify(response).sendRedirect("/register?error=missing_username");
    }

    @Test
    void onAuthenticationSuccess_Register_UsernameTaken() throws Exception {
        when(session.getAttribute("redirect_uri")).thenReturn("/register");
        when(session.getAttribute("pendingUsername")).thenReturn("takenuser");
        when(userService.findByEmail("test@example.com")).thenReturn(Optional.empty());
        when(userService.isUsernameAvailable("takenuser")).thenReturn(false);

        successHandler.onAuthenticationSuccess(request, response, authentication);

        verify(response).sendRedirect("/register?error=username_taken&retry=true");
        verify(session).removeAttribute("pendingUsername");
    }

    @Test
    void onAuthenticationSuccess_UnknownSource() throws Exception {
        when(session.getAttribute("redirect_uri")).thenReturn(null);
        when(userService.findByEmail("test@example.com")).thenReturn(Optional.of(testUser));

        successHandler.onAuthenticationSuccess(request, response, authentication);

        verify(response).sendRedirect("/?error=unknown_source");
    }
}
