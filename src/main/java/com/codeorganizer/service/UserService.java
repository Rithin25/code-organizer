package com.codeorganizer.service;

import com.codeorganizer.exception.ResourceNotFoundException;
import com.codeorganizer.entity.User;
import com.codeorganizer.repository.UserRepository;
import com.codeorganizer.exception.BusinessException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Optional;

@Service
@Transactional
public class UserService {

    private final UserRepository userRepository;

    @Autowired
    public UserService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public Optional<User> findByEmail(String email) {
        if (!StringUtils.hasText(email)) {
            throw new BusinessException("Email cannot be null or empty");
        }
        return userRepository.findByEmail(email);
    }

    @Transactional(readOnly = true)
    public Optional<User> findByUsername(String username) {
        if (!StringUtils.hasText(username)) {
            throw new BusinessException("Username cannot be null or empty");
        }
        return userRepository.findByUsername(username);
    }

    @Transactional(readOnly = true)
    public Optional<User> findByUsernameIgnoreCase(String username) {
        if (!StringUtils.hasText(username)) {
            throw new BusinessException("Username cannot be null or empty");
        }
        return userRepository.findByUsernameIgnoreCase(username);
    }

    @Transactional(readOnly = true)
    public List<User> searchUsers(String query, Pageable pageable) {
        if (!StringUtils.hasText(query)) {
            throw new BusinessException("Search query cannot be null or empty");
        }
        if (query.length() < 2) {
            throw new BusinessException("Search query must be at least 2 characters long");
        }
        return userRepository.searchUsers(query, pageable);
    }

    public User saveUser(User user) {
        if (user == null) {
            throw new BusinessException("User cannot be null");
        }

        validateUser(user);
        return userRepository.save(user);
    }

    public User createUser(String email, String username) {
        if (!StringUtils.hasText(email)) {
            throw new BusinessException("Email cannot be null or empty");
        }
        if (!StringUtils.hasText(username)) {
            throw new BusinessException("Username cannot be null or empty");
        }

        // Check if user already exists
        if (userRepository.findByEmail(email).isPresent()) {
            throw new BusinessException("User with this email already exists", "USER_EXISTS");
        }
        if (userRepository.findByUsernameIgnoreCase(username).isPresent()) {
            throw new BusinessException("Username is already taken", "USERNAME_TAKEN");
        }

        User user = new User();
        user.setEmail(email);
        user.setUsername(username);
        return saveUser(user);
    }

    public User updateUser(User user) {
        if (user == null) {
            throw new BusinessException("User cannot be null");
        }
        if (user.getId() == null) {
            throw new BusinessException("User ID cannot be null for update");
        }

        // Check if user exists
        if (!userRepository.existsById(user.getId())) {
            throw new ResourceNotFoundException("User", "id", user.getId());
        }

        validateUser(user);
        return userRepository.save(user);
    }

    @Transactional(readOnly = true)
    public boolean isUsernameAvailable(String username) {
        if (!StringUtils.hasText(username)) {
            return false;
        }
        return !userRepository.findByUsernameIgnoreCase(username).isPresent();
    }

    @Transactional(readOnly = true)
    public boolean isEmailRegistered(String email) {
        if (!StringUtils.hasText(email)) {
            return false;
        }
        return userRepository.findByEmail(email).isPresent();
    }

    @Transactional(readOnly = true)
    public User getUserByEmailOrThrow(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User", "email", email));
    }

    @Transactional(readOnly = true)
    public User getUserByUsernameOrThrow(String username) {
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException("User", "username", username));
    }

    @Transactional(readOnly = true)
    public List<User> getAllUsers() {
        return userRepository.findAll();
    }

    public void deleteUser(Long userId) {
        if (userId == null) {
            throw new BusinessException("User ID cannot be null");
        }
        if (!userRepository.existsById(userId)) {
            throw new ResourceNotFoundException("User", "id", userId);
        }
        userRepository.deleteById(userId);
    }

    @Transactional(readOnly = true)
    public boolean existsById(Long userId) {
        if (userId == null) {
            return false;
        }
        return userRepository.existsById(userId);
    }

    private void validateUser(User user) {
        if (!StringUtils.hasText(user.getEmail())) {
            throw new BusinessException("Email cannot be null or empty");
        }
        if (!StringUtils.hasText(user.getUsername())) {
            throw new BusinessException("Username cannot be null or empty");
        }
        if (user.getUsername().length() < 3 || user.getUsername().length() > 20) {
            throw new BusinessException("Username must be between 3 and 20 characters");
        }
        if (!user.getUsername().matches("^[a-zA-Z0-9_]+$")) {
            throw new BusinessException("Username can only contain letters, numbers, and underscores");
        }
        if (!isValidEmail(user.getEmail())) {
            throw new BusinessException("Invalid email format");
        }
    }

    private boolean isValidEmail(String email) {
        return email != null && email.matches("^[A-Za-z0-9+_.-]+@([A-Za-z0-9.-]+\\.[A-Za-z]{2,})$");
    }
}
