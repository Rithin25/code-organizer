package com.codeorganizer.entity;

import jakarta.persistence.*;
import lombok.Data;
import java.time.LocalDateTime;

@Entity
@Data
@Table(name = "solution_upvotes",
        uniqueConstraints = @UniqueConstraint(name = "uk_solution_upvote_user", columnNames = {"solution_id", "user_id"}),
        indexes = @Index(name = "idx_upvotes_solution_id", columnList = "solution_id"))
public class SolutionUpvote {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "solution_id", nullable = false)
    private Solution solution;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    private LocalDateTime createdAt = LocalDateTime.now();
}
