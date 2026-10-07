package com.codeorganizer.controller;

import com.codeorganizer.dto.UserProfileResponse;
import com.codeorganizer.entity.User;
import com.codeorganizer.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oauth2Login;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(ProfileController.class)
class ProfileControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private UserService userService;

    private User user;
    private UserProfileResponse profile;

    @BeforeEach
    void setUp() {
        user = new User();
        user.setId(1L);
        user.setVersion(0L);
        user.setEmail("test@example.com");
        user.setUsername("testuser");
        user.setPhone("1234567890");
        user.setDob(LocalDate.of(1990, 1, 1));
        profile = UserProfileResponse.from(user);
    }

    @Test
    void viewProfile_Success() throws Exception {
        when(userService.getProfileByEmail("test@example.com")).thenReturn(profile);

        mockMvc.perform(get("/profile")
                        .with(oauth2Login().attributes(attrs -> attrs.put("email", "test@example.com"))))
                .andExpect(status().isOk())
                .andExpect(view().name("profile"))
                .andExpect(model().attributeExists("user"));
    }

    @Test
    void editProfile_ShowForm_Success() throws Exception {
        when(userService.getProfileByEmail("test@example.com")).thenReturn(profile);

        mockMvc.perform(get("/profile/edit")
                        .with(oauth2Login().attributes(attrs -> attrs.put("email", "test@example.com"))))
                .andExpect(status().isOk())
                .andExpect(view().name("profile-edit"))
                .andExpect(model().attributeExists("user"));
    }

    @Test
    void updateProfile_WithoutFile_Success() throws Exception {
        when(userService.getProfileForUpdateByEmail("test@example.com")).thenReturn(profile);
        when(userService.updateProfile(eq(1L), nullable(Long.class), any(), any(), any()))
                .thenReturn(profile);

        mockMvc.perform(post("/profile/edit")
                        .param("dob", "1990-01-01")
                        .param("phone", "9876543210")
                        .param("version", "0")
                        .with(csrf())
                        .with(oauth2Login().attributes(attrs -> attrs.put("email", "test@example.com"))))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/profile"));

        verify(userService).updateProfile(eq(1L), nullable(Long.class), any(), eq("9876543210"), isNull());
    }

    @Test
    void updateProfile_WithValidFile_Success() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "profilePic", "test.jpg", "image/jpeg", "test image content".getBytes());

        when(userService.getProfileForUpdateByEmail("test@example.com")).thenReturn(profile);
        when(userService.updateProfile(eq(1L), eq(0L), any(), any(), any()))
                .thenReturn(profile);

        mockMvc.perform(multipart("/profile/edit")
                        .file(file)
                        .param("dob", "1990-01-01")
                        .param("phone", "9876543210")
                        .param("version", "0")
                        .with(csrf())
                        .with(oauth2Login().attributes(attrs -> attrs.put("email", "test@example.com"))))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/profile"));
    }

    @Test
    void updateProfile_FileTooLarge_ShowsError() throws Exception {
        MockMultipartFile largeFile = new MockMultipartFile(
                "profilePic", "large.jpg", "image/jpeg", new byte[3 * 1024 * 1024]); // 3MB

        when(userService.getProfileForUpdateByEmail("test@example.com")).thenReturn(profile);

        mockMvc.perform(multipart("/profile/edit")
                        .file(largeFile)
                        .param("dob", "1990-01-01")
                        .param("phone", "9876543210")
                        .param("version", "0")
                        .with(csrf())
                        .with(oauth2Login().attributes(attrs -> attrs.put("email", "test@example.com"))))
                .andExpect(status().isOk())
                .andExpect(view().name("profile-edit"))
                .andExpect(model().attribute("errorMsg", "File size exceeds 2MB limit. Please upload a smaller image."));
    }

    @Test
    void updateProfile_FutureDate_ShowsValidationError() throws Exception {
        when(userService.getProfileForUpdateByEmail("test@example.com")).thenReturn(profile);

        mockMvc.perform(post("/profile/edit")
                        .param("dob", "2999-01-01")
                        .param("phone", "9876543210")
                        .param("version", "0")
                        .with(csrf())
                        .with(oauth2Login().attributes(attrs -> attrs.put("email", "test@example.com"))))
                .andExpect(status().isOk())
                .andExpect(view().name("profile-edit"))
                .andExpect(model().attributeHasFieldErrors("profile", "dob"));

        verify(userService, never()).updateProfile(anyLong(), any(), any(), any(), any());
    }
}
