package com.codeorganizer.service;

import com.codeorganizer.exception.ResourceNotFoundException;
import com.codeorganizer.entity.Question;
import com.codeorganizer.entity.User;
import com.codeorganizer.repository.QuestionRepository;
import com.codeorganizer.exception.BusinessException;
import com.codeorganizer.exception.AccessDeniedException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Optional;
import java.util.ArrayList;

@Service
@Transactional
public class QuestionService {

    private final QuestionRepository questionRepository;

    @Autowired
    public QuestionService(QuestionRepository questionRepository) {
        this.questionRepository = questionRepository;
    }

    @Transactional(readOnly = true)
    public List<Question> getQuestionsByUser(User user) {
        if (user == null) {
            throw new BusinessException("User cannot be null");
        }
        List<Question> questions = questionRepository.findByUser(user);
        return questions != null ? questions : new ArrayList<>();
    }

    @Transactional(readOnly = true)
    public List<Question> getQuestionsByUserWithFilters(User user, String search, Integer difficulty, List<String> topics) {
        if (user == null) {
            throw new BusinessException("User cannot be null");
        }

        try {
            if (topics != null && !topics.isEmpty()) {
                return questionRepository.findByUserWithAllFilters(user, search, difficulty, topics);
            } else if (search != null || difficulty != null) {
                return questionRepository.findByUserWithTitleAndDifficulty(user, search, difficulty);
            } else {
                return questionRepository.findByUser(user);
            }
        } catch (Exception e) {
            return new ArrayList<>();
        }
    }

    @Transactional(readOnly = true)
    public List<Question> getPublicQuestionsByUser(User user) {
        if (user == null) {
            throw new BusinessException("User cannot be null");
        }
        List<Question> questions = questionRepository.findPublicQuestionsByUser(user);
        return questions != null ? questions : new ArrayList<>();
    }

    @Transactional(readOnly = true)
    public List<Question> getAllPublicQuestions() {
        return questionRepository.findAllPublicQuestions();
    }

    @Transactional(readOnly = true)
    public Optional<Question> getQuestionById(Long id) {
        if (id == null) {
            throw new BusinessException("Question ID cannot be null");
        }
        return questionRepository.findById(id);
    }

    @Transactional(readOnly = true)
    public Question getQuestionByIdOrThrow(Long id) {
        return questionRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Question", "id", id));
    }

    public Question createQuestion(Question question, List<String> topics, boolean isPublic, User user) {
        if (question == null) {
            throw new BusinessException("Question cannot be null");
        }
        if (user == null) {
            throw new BusinessException("User cannot be null");
        }

        validateQuestion(question);

        question.setUser(user);

        if (topics != null && !topics.isEmpty()) {
            question.setTopics(topics);
        }

        question.setPublic(isPublic);

        return questionRepository.save(question);
    }

    public Question updateQuestion(Long questionId, Question updatedQuestion, List<String> topics, boolean isPublic, User user) {
        if (questionId == null) {
            throw new BusinessException("Question ID cannot be null");
        }
        if (updatedQuestion == null) {
            throw new BusinessException("Updated question cannot be null");
        }
        if (user == null) {
            throw new BusinessException("User cannot be null");
        }

        Question existingQuestion = getQuestionByIdOrThrow(questionId);

        // Ensure the question belongs to the current user
        if (!existingQuestion.getUser().getId().equals(user.getId())) {
            throw new AccessDeniedException("Access denied: Question does not belong to the user");
        }

        validateQuestion(updatedQuestion);

        // Update fields
        existingQuestion.setTitle(updatedQuestion.getTitle());
        existingQuestion.setDifficulty(updatedQuestion.getDifficulty());
        existingQuestion.setQuestionUrl(updatedQuestion.getQuestionUrl());

        if (topics != null && !topics.isEmpty()) {
            existingQuestion.setTopics(topics);
        } else {
            existingQuestion.setTopics(new ArrayList<>());
        }

        existingQuestion.setPublic(isPublic);

        return questionRepository.save(existingQuestion);
    }

    public Question toggleQuestionPrivacy(Long questionId, User user) {
        if (questionId == null) {
            throw new BusinessException("Question ID cannot be null");
        }
        if (user == null) {
            throw new BusinessException("User cannot be null");
        }

        Question question = getQuestionByIdOrThrow(questionId);

        // Ensure the question belongs to the current user
        if (!question.getUser().getId().equals(user.getId())) {
            throw new AccessDeniedException("Access denied: Question does not belong to the user");
        }

        question.setPublic(!question.isPublic());
        return questionRepository.save(question);
    }

    public void deleteQuestion(Long questionId, User user) {
        if (questionId == null) {
            throw new BusinessException("Question ID cannot be null");
        }
        if (user == null) {
            throw new BusinessException("User cannot be null");
        }

        Question question = getQuestionByIdOrThrow(questionId);

        // Ensure the question belongs to the current user
        if (!question.getUser().getId().equals(user.getId())) {
            throw new AccessDeniedException("Access denied: Question does not belong to the user");
        }

        questionRepository.delete(question);
    }

    @Transactional(readOnly = true)
    public long countQuestionsByUser(User user) {
        if (user == null) {
            throw new BusinessException("User cannot be null");
        }
        return questionRepository.countByUser(user);
    }

    @Transactional(readOnly = true)
    public long countPublicQuestionsByUser(User user) {
        if (user == null) {
            throw new BusinessException("User cannot be null");
        }
        return questionRepository.countPublicQuestionsByUser(user);
    }

    @Transactional(readOnly = true)
    public boolean isOwner(Long questionId, User user) {
        if (questionId == null || user == null) {
            return false;
        }
        Optional<Question> question = questionRepository.findById(questionId);
        return question.isPresent() && question.get().getUser().getId().equals(user.getId());
    }

    @Transactional(readOnly = true)
    public boolean exists(Long questionId) {
        if (questionId == null) {
            return false;
        }
        return questionRepository.existsById(questionId);
    }

    private void validateQuestion(Question question) {
        if (!StringUtils.hasText(question.getTitle())) {
            throw new BusinessException("Question title cannot be null or empty");
        }
        if (question.getTitle().length() > 255) {
            throw new BusinessException("Question title cannot exceed 255 characters");
        }
        if (question.getDifficulty() == null) {
            throw new BusinessException("Question difficulty must be specified");
        }
        if (question.getDifficulty() < 1 || question.getDifficulty() > 5) {
            throw new BusinessException("Question difficulty must be between 1 and 5");
        }
        if (question.getQuestionUrl() != null && !question.getQuestionUrl().isEmpty()) {
            if (!isValidUrl(question.getQuestionUrl())) {
                throw new BusinessException("Invalid question URL format");
            }
        }
    }

    private boolean isValidUrl(String url) {
        try {
            new java.net.URL(url);
            return true;
        } catch (java.net.MalformedURLException e) {
            return false;
        }
    }
}
