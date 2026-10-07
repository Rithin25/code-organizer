package com.codeorganizer.security;

import com.codeorganizer.entity.User;
import com.codeorganizer.service.UserService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.user.OAuth2User;

import java.util.Optional;

import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OAuth2LoginSuccessHandlerTest {
    @Mock private UserService userService;
    @Mock private HttpServletRequest request;
    @Mock private HttpServletResponse response;
    @Mock private OAuth2AuthenticationToken authentication;
    @Mock private OAuth2User oauthUser;
    @InjectMocks private OAuth2LoginSuccessHandler successHandler;

    @BeforeEach
    void setUp() {
        when(authentication.getPrincipal()).thenReturn(oauthUser);
        when(oauthUser.getAttribute("email")).thenReturn("test@example.com");
    }

    @Test
    void existingUserRedirectsHome() throws Exception {
        when(userService.findByEmail("test@example.com")).thenReturn(Optional.of(new User()));

        successHandler.onAuthenticationSuccess(request, response, authentication);

        verify(response).sendRedirect("/home");
        verify(userService, never()).createUser(anyString(), anyString());
    }

    @Test
    void newUserRedirectsToRegistrationForm() throws Exception {
        when(userService.findByEmail("test@example.com")).thenReturn(Optional.empty());

        successHandler.onAuthenticationSuccess(request, response, authentication);

        verify(response).sendRedirect("/register");
        verify(userService, never()).createUser(anyString(), anyString());
    }
}
