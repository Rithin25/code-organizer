package com.codeorganizer.service;

import com.codeorganizer.config.CacheNames;
import com.codeorganizer.dto.UserProfileResponse;
import com.codeorganizer.dto.UserSearchResponse;
import com.codeorganizer.exception.ResourceNotFoundException;
import com.codeorganizer.entity.User;
import com.codeorganizer.repository.UserRepository;
import com.codeorganizer.exception.BusinessException;
import com.codeorganizer.exception.ConflictException;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Objects;

@Service
@Transactional
public class UserService {

    private final UserRepository userRepository;
    private final CacheManager cacheManager;


    public UserService(UserRepository userRepository, CacheManager cacheManager) {
        this.userRepository = userRepository;
        this.cacheManager = cacheManager;
    }

    @Transactional(readOnly = true)
    public Optional<User> findByEmail(String email) {
        if (!StringUtils.hasText(email)) {
            throw new BusinessException("Email cannot be null or empty");
        }
        return userRepository.findByEmail(normalizeEmail(email));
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
    public List<UserSearchResponse> searchUserResponses(String query, Pageable pageable) {
        return searchUsers(query, pageable).stream()
                .map(user -> new UserSearchResponse(
                        user.getId(), user.getUsername(), user.getUsername(), user.getProfilePictureUrl()))
                .toList();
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

        normalizeIdentity(user);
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

        String normalizedEmail = normalizeEmail(email);
        String trimmedUsername = username.trim();

        // These checks provide a friendly response; database constraints remain
        // the final authority when requests race across multiple app instances.
        if (userRepository.findByEmail(normalizedEmail).isPresent()) {
            throw new BusinessException("User with this email already exists", "USER_EXISTS");
        }
        if (userRepository.findByUsernameIgnoreCase(trimmedUsername).isPresent()) {
            throw new BusinessException("Username is already taken", "USERNAME_TAKEN");
        }

        User user = new User();
        user.setEmail(normalizedEmail);
        user.setUsername(trimmedUsername);

        try {
            User savedUser = saveUser(user);
            userRepository.flush();
            return savedUser;
        } catch (DataIntegrityViolationException ex) {
            throw new ConflictException("Email or username is already registered", ex);
        }
    }

    public User updateUser(User user, Long expectedVersion) {
        if (user == null) {
            throw new BusinessException("User cannot be null");
        }
        if (user.getId() == null) {
            throw new BusinessException("User ID cannot be null for update");
        }

        User existingUser = userRepository.findById(user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", user.getId()));
        assertExpectedVersion(existingUser, expectedVersion);

        String oldUsername = normalizeUsername(existingUser.getUsername());
        String oldEmail = normalizeEmail(existingUser.getEmail());

        existingUser.setUsername(user.getUsername());
        existingUser.setEmail(user.getEmail());
        existingUser.setPhone(user.getPhone());
        existingUser.setDob(user.getDob());
        existingUser.setProfilePictureUrl(user.getProfilePictureUrl());

        normalizeIdentity(existingUser);
        validateUser(existingUser);

        try {
            // existingUser is managed; dirty checking persists it at flush/commit.
            userRepository.flush();
            evictProfileKeys(oldUsername, oldEmail,
                    normalizeUsername(existingUser.getUsername()),
                    normalizeEmail(existingUser.getEmail()));
            return existingUser;
        } catch (DataIntegrityViolationException ex) {
            throw new ConflictException("Email or username is already registered", ex);
        }
    }

    public UserProfileResponse updateProfile(Long userId, Long expectedVersion,
                                             java.time.LocalDate dob, String phone,
                                             String profilePictureUrl) {
        User submitted = new User();
        User existing = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", userId));
        submitted.setId(existing.getId());
        submitted.setUsername(existing.getUsername());
        submitted.setEmail(existing.getEmail());
        submitted.setDob(dob);
        submitted.setPhone(phone);
        submitted.setProfilePictureUrl(profilePictureUrl == null
                ? existing.getProfilePictureUrl() : profilePictureUrl);
        return UserProfileResponse.from(updateUser(submitted, expectedVersion));
    }

    @Transactional(readOnly = true)
    public void assertExpectedVersion(Long userId, Long expectedVersion) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", userId));
        assertExpectedVersion(user, expectedVersion);
    }

    public void assertExpectedVersion(User user, Long expectedVersion) {
        if (user == null || !Objects.equals(user.getVersion(), expectedVersion)) {
            throw new ConflictException("Profile was changed by another request. Refresh and try again.");
        }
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
        return userRepository.findByEmail(normalizeEmail(email)).isPresent();
    }

    @Transactional(readOnly = true)
    public User getUserByEmailOrThrow(String email) {
        return userRepository.findByEmail(normalizeEmail(email))
                .orElseThrow(() -> new ResourceNotFoundException("User", "email", email));
    }

    @Transactional(readOnly = true)
    public User getUserByUsernameOrThrow(String username) {
        return userRepository.findByUsernameIgnoreCase(username)
                .orElseThrow(() -> new ResourceNotFoundException("User", "username", username));
    }

    @Cacheable(cacheNames = CacheNames.USER_PROFILES_BY_USERNAME,
            key = "#username == null ? '' : #username.trim().toLowerCase()",
            sync = true)
    @Transactional(readOnly = true)
    public UserProfileResponse getProfileByUsername(String username) {
        if (!StringUtils.hasText(username)) {
            throw new BusinessException("Username cannot be null or empty");
        }
        return userRepository.findByUsernameIgnoreCase(username.trim())
                .map(UserProfileResponse::from)
                .orElseThrow(() -> new ResourceNotFoundException("User", "username", username));
    }

    @Transactional(readOnly = true)
    public UserProfileResponse getProfileForUpdateByEmail(String email) {
        return UserProfileResponse.from(getUserByEmailOrThrow(email));
    }

    @Cacheable(cacheNames = CacheNames.USER_PROFILES_BY_EMAIL,
            key = "#email == null ? '' : #email.trim().toLowerCase()",
            sync = true)
    @Transactional(readOnly = true)
    public UserProfileResponse getProfileByEmail(String email) {
        if (!StringUtils.hasText(email)) {
            throw new BusinessException("Email cannot be null or empty");
        }
        String normalizedEmail = normalizeEmail(email);
        return userRepository.findByEmail(normalizedEmail)
                .map(UserProfileResponse::from)
                .orElseThrow(() -> new ResourceNotFoundException("User", "email", email));
    }

    @Transactional(readOnly = true)
    public List<User> getAllUsers() {
        return userRepository.findAll();
    }

    public void deleteUser(Long userId) {
        if (userId == null) {
            throw new BusinessException("User ID cannot be null");
        }

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", userId));
        String usernameKey = normalizeUsername(user.getUsername());
        String emailKey = normalizeEmail(user.getEmail());

        userRepository.delete(user);
        userRepository.flush();
        evictProfileKeys(usernameKey, emailKey, usernameKey, emailKey);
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

    private void normalizeIdentity(User user) {
        user.setEmail(normalizeEmail(user.getEmail()));
        user.setUsername(user.getUsername() == null ? null : user.getUsername().trim());
        user.setNormalizedUsername(user.getUsername() == null
                ? null
                : user.getUsername().toLowerCase(Locale.ROOT));
    }

    private void evictProfileKeys(String oldUsername,
                                  String oldEmail,
                                  String newUsername,
                                  String newEmail) {
        evict(CacheNames.USER_PROFILES_BY_USERNAME, oldUsername);
        if (!Objects.equals(oldUsername, newUsername)) {
            evict(CacheNames.USER_PROFILES_BY_USERNAME, newUsername);
        }

        evict(CacheNames.USER_PROFILES_BY_EMAIL, oldEmail);
        if (!Objects.equals(oldEmail, newEmail)) {
            evict(CacheNames.USER_PROFILES_BY_EMAIL, newEmail);
        }
    }

    private void evict(String cacheName, String key) {
        if (!StringUtils.hasText(key)) {
            return;
        }
        Cache cache = cacheManager.getCache(cacheName);
        if (cache != null) {
            cache.evict(key);
        }
    }

    private String normalizeUsername(String username) {
        return username == null ? null : username.trim().toLowerCase(Locale.ROOT);
    }

    private String normalizeEmail(String email) {
        return email == null ? null : email.trim().toLowerCase(Locale.ROOT);
    }

    private boolean isValidEmail(String email) {
        return email != null && email.matches("^[A-Za-z0-9+_.-]+@([A-Za-z0-9.-]+\\.[A-Za-z]{2,})$");
    }
}
