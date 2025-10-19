package com.codeorganizer.entity;

import jakarta.persistence.*;
import lombok.Data;
import java.util.List;

@Entity
@Data
public class Question {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String title;
    private Integer difficulty; // Changed from int to Integer to allow null values
    private boolean isPublic;

    @Column(length = 1000)
    private String questionUrl; // URL to the original question (e.g., LeetCode, HackerRank)

    @ElementCollection
    @CollectionTable(name = "question_topics", joinColumns = @JoinColumn(name = "question_id"))
    @Column(name = "topic")
    private List<String> topics; // List of topics like "Array", "String", etc.

    // REVERTED: Using proper foreign key relationship
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @OneToOne(fetch = FetchType.LAZY, cascade = CascadeType.ALL)
    @JoinColumn(name = "solution_id")
    private Solution solution;

    // Explicit getter and setter methods to fix Spring binding issue
    public boolean isPublic() {
        return isPublic;
    }

    public void setPublic(boolean isPublic) {
        this.isPublic = isPublic;
    }

    // Alternative getter for Spring form binding compatibility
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
                // Don't include solution to avoid circular reference
                '}';
    }
}
