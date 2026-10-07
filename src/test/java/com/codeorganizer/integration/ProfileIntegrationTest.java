package com.codeorganizer.integration;

import com.codeorganizer.entity.User;
import com.codeorganizer.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oauth2Login;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class ProfileIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    private User testUser;

    @BeforeEach
    void setUp() {
        testUser = new User();
        testUser.setEmail("integration@test.com");
        testUser.setUsername("integrationuser");
        testUser.setPhone("1234567890");
        testUser.setDob(LocalDate.of(1990, 1, 1));
        testUser = userRepository.saveAndFlush(testUser);
    }

    @Test
    void updateProfile_EndToEnd_Success() throws Exception {
        mockMvc.perform(post("/profile/edit")
                        .param("phone", "9876543210")
                        .param("dob", "1995-05-15")
                        .param("version", String.valueOf(testUser.getVersion()))
                        .with(csrf())
                        .with(oauth2Login().attributes(attrs -> attrs.put("email", "integration@test.com"))))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/profile"));

        // Verify database update
        User updatedUser = userRepository.findById(testUser.getId()).get();
        assertThat(updatedUser.getPhone()).isEqualTo("9876543210");
        assertThat(updatedUser.getDob()).isEqualTo(LocalDate.of(1995, 5, 15));
    }

    @Test
    void viewProfile_EndToEnd_Success() throws Exception {
        mockMvc.perform(get("/profile")
                        .with(oauth2Login().attributes(attrs -> attrs.put("email", "integration@test.com"))))
                .andExpect(status().isOk())
                .andExpect(view().name("profile"))
                .andExpect(model().attributeExists("user"));
    }
}
