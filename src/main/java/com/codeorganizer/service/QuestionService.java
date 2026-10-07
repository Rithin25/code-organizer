package com.codeorganizer.service;

import com.codeorganizer.dto.QuestionPrivacyResponse;
import com.codeorganizer.dto.QuestionRequest;
import com.codeorganizer.dto.QuestionResponse;
import com.codeorganizer.exception.ResourceNotFoundException;
import com.codeorganizer.entity.Question;
import com.codeorganizer.entity.User;
import com.codeorganizer.repository.QuestionRepository;
import com.codeorganizer.exception.BusinessException;
import com.codeorganizer.exception.AccessDeniedException;
import com.codeorganizer.exception.ConflictException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Optional;
import java.util.ArrayList;
import java.util.Objects;

@Service
@Transactional
public class QuestionService {

    private final QuestionRepository questionRepository;
    private final UserService userService;

    @Autowired
    public QuestionService(QuestionRepository questionRepository, UserService userService) {
        this.questionRepository = questionRepository;
        this.userService = userService;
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
    public List<QuestionResponse> getQuestionResponsesByUserWithFilters(String email, String search, Integer difficulty, List<String> topics) {
        return getQuestionResponsesByUserWithFilters(
                userService.getUserByEmailOrThrow(email), search, difficulty, topics);
    }

    @Transactional(readOnly = true)
    public List<QuestionResponse> getQuestionResponsesByUserWithFilters(User user, String search, Integer difficulty, List<String> topics) {
        if (user == null) {
            throw new BusinessException("User cannot be null");
        }

        List<Question> questions;
        if (topics != null && !topics.isEmpty()) {
            questions = questionRepository.findByUserWithAllFilters(user, search, difficulty, topics);
        } else if (search != null || difficulty != null) {
            questions = questionRepository.findByUserWithTitleAndDifficulty(user, search, difficulty);
        } else {
            questions = questionRepository.findByUser(user);
        }
        return questions.stream().map(QuestionResponse::from).toList();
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
    public List<QuestionResponse> getPublicQuestionResponsesByUserId(Long userId) {
        return getPublicQuestionsByUserId(userId).stream().map(QuestionResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public List<Question> getPublicQuestionsByUserId(Long userId) {
        if (userId == null) {
            throw new BusinessException("User ID cannot be null");
        }
        List<Question> questions = questionRepository.findPublicQuestionsByUserId(userId);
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

    public QuestionResponse createQuestion(QuestionRequest request, String email) {
        return createQuestion(request, userService.getUserByEmailOrThrow(email));
    }

    public QuestionResponse createQuestion(QuestionRequest request, User user) {
        if (request == null) {
            throw new BusinessException("Question cannot be null");
        }
        if (user == null) {
            throw new BusinessException("User cannot be null");
        }

        validateQuestion(request);

        Question question = new Question();
        question.setTitle(request.getTitle());
        question.setDifficulty(request.getDifficulty());
        question.setQuestionUrl(request.getQuestionUrl());
        question.setUser(user);
        question.setTopics(request.getTopics() == null
                ? new ArrayList<>() : new ArrayList<>(request.getTopics()));
        question.setPublic(request.isPublicQuestion());

        return QuestionResponse.from(questionRepository.save(question));
    }

    public QuestionResponse updateQuestion(Long questionId, QuestionRequest request, String email) {
        return updateQuestion(questionId, request, userService.getUserByEmailOrThrow(email));
    }

    public QuestionResponse updateQuestion(Long questionId, QuestionRequest request, User user) {
        if (questionId == null) {
            throw new BusinessException("Question ID cannot be null");
        }
        if (request == null) {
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
        if (!Objects.equals(existingQuestion.getVersion(), request.getVersion())) {
            throw new ConflictException("Question was changed by another request. Refresh and try again.");
        }

        validateQuestion(request);

        // Update fields
        existingQuestion.setTitle(request.getTitle());
        existingQuestion.setDifficulty(request.getDifficulty());
        existingQuestion.setQuestionUrl(request.getQuestionUrl());

        existingQuestion.setTopics(request.getTopics() == null
                ? new ArrayList<>() : new ArrayList<>(request.getTopics()));
        existingQuestion.setPublic(request.isPublicQuestion());

        return QuestionResponse.from(existingQuestion);
    }

    @Transactional(readOnly = true)
    public QuestionRequest getOwnedQuestionForEdit(Long questionId, String email) {
        return getOwnedQuestionForEdit(questionId, userService.getUserByEmailOrThrow(email));
    }

    @Transactional(readOnly = true)
    public QuestionRequest getOwnedQuestionForEdit(Long questionId, User user) {
        if (user == null) {
            throw new BusinessException("User cannot be null");
        }
        Question question = getQuestionByIdOrThrow(questionId);
        if (!question.getUser().getId().equals(user.getId())) {
            throw new AccessDeniedException("Question does not belong to the current user");
        }
        return QuestionRequest.from(question);
    }

    public QuestionPrivacyResponse toggleQuestionPrivacy(Long questionId, String email) {
        return toggleQuestionPrivacy(questionId, userService.getUserByEmailOrThrow(email));
    }

    public QuestionPrivacyResponse toggleQuestionPrivacy(Long questionId, User user) {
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
        return QuestionPrivacyResponse.changedTo(question.isPublic());
    }

    public void deleteQuestion(Long questionId, String email) {
        deleteQuestion(questionId, userService.getUserByEmailOrThrow(email));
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

    private void validateQuestion(QuestionRequest question) {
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
