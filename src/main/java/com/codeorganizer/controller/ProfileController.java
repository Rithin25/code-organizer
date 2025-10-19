package com.codeorganizer.controller;

import com.codeorganizer.entity.User;
import com.codeorganizer.service.UserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.IOException;
import java.net.MalformedURLException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;

@Controller
public class ProfileController {

    private final UserService userService;

    // Upload directory outside src/resources/static
    public static final String UPLOAD_DIR = "uploads/profile-pics/";

    @Autowired
    public ProfileController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping("/profile")
    public String viewProfile(OAuth2AuthenticationToken token, Model model) {
        String email = token.getPrincipal().getAttribute("email");
        User user = userService.findByEmail(email).orElse(null);
        model.addAttribute("user", user);
        return "profile";
    }

    @GetMapping("/profile/edit")
    public String editProfile(OAuth2AuthenticationToken token, Model model) {
        String email = token.getPrincipal().getAttribute("email");
        User user = userService.findByEmail(email).orElse(null);
        model.addAttribute("user", user);
        return "profile-edit";
    }

    @PostMapping("/profile/edit")
    public String updateProfile(
            OAuth2AuthenticationToken token,
            @RequestParam(value = "dob", required = false) String dob,
            @RequestParam(value = "phone", required = false) String phone,
            @RequestParam(value = "profilePic", required = false) MultipartFile profilePic,
            Model model
    ) {
        String email = token.getPrincipal().getAttribute("email");
        User user = userService.findByEmail(email).orElse(null);

        if (user == null) {
            return "redirect:/login";
        }

        user.setPhone(phone);
        if (dob != null && !dob.isEmpty()) {
            user.setDob(LocalDate.parse(dob));
        } else {
            user.setDob(null);
        }

        try {
            if (profilePic != null && !profilePic.isEmpty()) {
                if (profilePic.getSize() > 2 * 1024 * 1024) {
                    model.addAttribute("user", user);
                    model.addAttribute("errorMsg", "File size exceeds 2MB limit. Please upload a smaller image.");
                    return "profile-edit";
                }

                String extension = profilePic.getOriginalFilename()
                        .substring(profilePic.getOriginalFilename().lastIndexOf('.'));
                String fileName = "avatar_" + user.getId() + "_" + System.currentTimeMillis() + extension;
                File directory = new File(UPLOAD_DIR);
                if (!directory.exists()) {
                    directory.mkdirs();
                }

                Path path = Paths.get(UPLOAD_DIR, fileName);
                profilePic.transferTo(path);
                // Save only filename in DB
                user.setProfilePictureUrl(fileName);
            }
        } catch (IOException e) {
            model.addAttribute("errorMsg", "Error uploading file. Please try again.");
            model.addAttribute("user", user);
            return "profile-edit";
        }

        userService.updateUser(user);
        return "redirect:/profile";
    }

    @GetMapping("/profile-pics/{filename:.+}")
    @ResponseBody
    public ResponseEntity<Resource> serveProfilePic(@PathVariable String filename) throws MalformedURLException {
        Path file = Paths.get(UPLOAD_DIR).resolve(filename);
        Resource resource = new UrlResource(file.toUri());

        if (!resource.exists() || !resource.isReadable()) {
            return ResponseEntity.notFound().build();
        }

        String contentType = "image/jpeg"; // default
        try {
            contentType = Files.probeContentType(file);
        } catch (IOException e) {
            // ignore
        }

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_TYPE, contentType)
                .body(resource);
    }
}
