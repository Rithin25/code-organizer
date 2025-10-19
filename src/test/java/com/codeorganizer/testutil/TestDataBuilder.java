package com.codeorganizer.testutil;

import com.codeorganizer.entity.Question;
import com.codeorganizer.entity.Solution;
import com.codeorganizer.entity.User;

import java.util.Arrays;
import java.util.List;

public class TestDataBuilder {

    public static User createUser(String email, String username) {
        User user = new User();
        user.setEmail(email);
        user.setUsername(username);
        return user;
    }

    public static Question createQuestion(String title, int difficulty, List<String> topics, boolean isPublic, User user) {
        Question question = new Question();
        question.setTitle(title);
        question.setDifficulty(difficulty);
        question.setTopics(topics);
        question.setPublic(isPublic);
        question.setUser(user);
        return question;
    }

    public static Solution createSolution(String description, String code, User user, Question question) {
        Solution solution = new Solution();
        solution.setDescription(description);
        solution.setCode(code);
        solution.setUser(user);
        solution.setQuestion(question);
        return solution;
    }

    public static Question createDefaultQuestion(User user) {
        return createQuestion("Default Question", 2, Arrays.asList("Array", "String"), true, user);
    }

    public static User createDefaultUser() {
        return createUser("test@example.com", "testuser");
    }
}
