package com.codeorganizer.entity;

import jakarta.persistence.*;
import lombok.Data;
import java.util.List;

@Entity
@Data
@Table(name = "question", indexes = {
        @Index(name = "idx_questions_user_id", columnList = "user_id"),
        @Index(name = "idx_questions_is_public", columnList = "is_public"),
        @Index(name = "idx_questions_user_public", columnList = "user_id,is_public"),
        @Index(name = "idx_questions_difficulty", columnList = "difficulty")
})
public class Question {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String title;

    @Column(nullable = false)
    private Integer difficulty;

    private boolean isPublic;

    @Version
    private Long version;

    @Column(length = 1000)
    private String questionUrl; // URL to the original question (e.g., LeetCode, HackerRank)

    @ElementCollection
    @CollectionTable(name = "question_topics", joinColumns = @JoinColumn(name = "question_id"))
    @Column(name = "topic")
    private List<String> topics; // List of topics like "Array", "String", etc.

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @OneToOne(fetch = FetchType.LAZY, cascade = CascadeType.ALL)
    @JoinColumn(name = "solution_id", unique = true)
    private Solution solution;

    public boolean isPublic() {
        return isPublic;
    }

    public void setPublic(boolean isPublic) {
        this.isPublic = isPublic;
    }

    public boolean getIsPublic() {
        return isPublic;
    }

    public void setIsPublic(boolean isPublic) {
        this.isPublic = isPublic;
    }

    // Helper method to get difficulty as string for display
    public String getDifficultyText() {
        if (difficulty == null) return "Not Set";
        switch (difficulty) {
            case 1: return "Easy";
            case 2: return "Medium";
            case 3: return "Hard";
            case 4: return "Expert";
            case 5: return "Master";
            default: return "Unknown";
        }
    }

    // Helper method to get topics as comma-separated string for display
    public String getTopicsAsString() {
        if (topics == null || topics.isEmpty()) {
            return "";
        }
        return String.join(", ", topics);
    }

    @Override
    public String toString() {
        return "Question{" +
                "id=" + id +
                ", title='" + title + '\'' +
                ", difficulty=" + difficulty +
                ", isPublic=" + isPublic +
                ", questionUrl='" + questionUrl + '\'' +
                ", userId=" + (user != null ? user.getId() : null) +
                '}';
    }
}
