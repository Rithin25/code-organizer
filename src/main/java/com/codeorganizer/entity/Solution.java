package com.codeorganizer.entity;

import jakarta.persistence.*;
import lombok.Data;
import java.time.LocalDateTime;
import java.util.List;

@Entity
@Data
@Table(name = "solution", indexes = {
        @Index(name = "idx_solutions_user_id", columnList = "user_id")
})
public class Solution {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(length = 4000)
    private String description;

    @Column(length = 8000)
    private String code;

    private int upvotes = 0;

    @Version
    private Long version;

    private LocalDateTime createdAt = LocalDateTime.now();

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user; // who posted solution

    @OneToMany(mappedBy = "solution", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<Comment> comments;

    @OneToOne(mappedBy = "solution")
    private Question question;

    @Override
    public String toString() {
        return "Solution{" +
                "id=" + id +
                ", description='" + description + '\'' +
                ", code='" + code + '\'' +
                ", upvotes=" + upvotes +
                ", userId=" + (user != null ? user.getId() : null) +
                ", questionId=" + (question != null ? question.getId() : null) +
                // Don't include question to avoid circular reference
                '}';
    }
}
