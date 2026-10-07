package com.codeorganizer.entity;

import jakarta.persistence.*;
import lombok.Data;
import java.time.LocalDate;
import java.util.Locale;

@Entity
@Data
@Table(name = "users",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_users_email", columnNames = "email"),
                @UniqueConstraint(name = "uk_users_normalized_username", columnNames = "normalized_username")
        })
public class User {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String email;

    @Column(nullable = false, length = 20)
    private String username;

    @Column(name = "normalized_username", nullable = false, length = 20)
    private String normalizedUsername;

    @Version
    private Long version;

    private String profilePictureUrl;
    private LocalDate dob;
    private String phone;

    @PrePersist
    @PreUpdate
    private void normalizeIdentity() {
        if (email != null) {
            email = email.trim().toLowerCase(Locale.ROOT);
        }
        if (username != null) {
            username = username.trim();
            normalizedUsername = username.toLowerCase(Locale.ROOT);
        }
    }

    @Override
    public String toString() {
        return "User{" +
                "id=" + id +
                ", username='" + username + '\'' +
                '}';
    }

}
