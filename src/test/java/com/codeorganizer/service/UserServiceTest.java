package com.codeorganizer.service;

import com.codeorganizer.entity.User;
import com.codeorganizer.exception.BusinessException;
import com.codeorganizer.exception.ConflictException;
import com.codeorganizer.exception.ResourceNotFoundException;
import com.codeorganizer.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.data.domain.PageRequest;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private CacheManager cacheManager;

    @InjectMocks
    private UserService userService;

    private User user;

    @BeforeEach
    void setUp() {
        user = new User();
        user.setId(1L);
        user.setEmail("test@example.com");
        user.setUsername("testuser");
    }

    @Test
    void findByEmail_Success() {
        when(userRepository.findByEmail("test@example.com")).thenReturn(Optional.of(user));

        Optional<User> result = userService.findByEmail("test@example.com");

        assertThat(result).isPresent();
        assertThat(result.get().getEmail()).isEqualTo("test@example.com");
    }

    @Test
    void findByEmail_EmptyEmail_ThrowsException() {
        assertThatThrownBy(() -> userService.findByEmail(""))
                .isInstanceOf(BusinessException.class)
                .hasMessage("Email cannot be null or empty");
    }

    @Test
    void createUser_Success() {
        when(userRepository.findByEmail("new@example.com")).thenReturn(Optional.empty());
        when(userRepository.findByUsernameIgnoreCase("newuser")).thenReturn(Optional.empty());
        when(userRepository.save(any(User.class))).thenReturn(user);

        User result = userService.createUser("new@example.com", "newuser");

        assertThat(result).isNotNull();
        verify(userRepository).save(any(User.class));
    }

    @Test
    void createUser_UserExists_ThrowsException() {
        when(userRepository.findByEmail("test@example.com")).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> userService.createUser("test@example.com", "newuser"))
                .isInstanceOf(BusinessException.class)
                .hasMessage("User with this email already exists");
    }

    @Test
    void createUser_UsernameExists_ThrowsException() {
        when(userRepository.findByEmail("new@example.com")).thenReturn(Optional.empty());
        when(userRepository.findByUsernameIgnoreCase("testuser")).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> userService.createUser("new@example.com", "testuser"))
                .isInstanceOf(BusinessException.class)
                .hasMessage("Username is already taken");
    }

    @Test
    void saveUser_DoesNotEvictProfileCaches() {
        when(userRepository.save(user)).thenReturn(user);

        userService.saveUser(user);

        verifyNoInteractions(cacheManager);
    }

    @Test
    void deleteUser_EvictsOnlyDeletedUsersProfileKeys() {
        Cache usernameCache = mock(Cache.class);
        Cache emailCache = mock(Cache.class);
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(cacheManager.getCache(com.codeorganizer.config.CacheNames.USER_PROFILES_BY_USERNAME))
                .thenReturn(usernameCache);
        when(cacheManager.getCache(com.codeorganizer.config.CacheNames.USER_PROFILES_BY_EMAIL))
                .thenReturn(emailCache);

        userService.deleteUser(1L);

        verify(userRepository).delete(user);
        verify(userRepository).flush();
        verify(usernameCache).evict("testuser");
        verify(emailCache).evict("test@example.com");
        verify(usernameCache, never()).clear();
        verify(emailCache, never()).clear();
    }

    @Test
    void updateUser_WhenExpectedVersionMatches_SavesUser() {
        user.setVersion(2L);
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));

        User result = userService.updateUser(user, 2L);

        assertThat(result).isSameAs(user);
        verify(userRepository).findById(1L);
        verify(userRepository).flush();
    }

    @Test
    void updateUser_EvictsOldAndNewIdentityCacheKeys() {
        User existingUser = new User();
        existingUser.setId(1L);
        existingUser.setUsername("olduser");
        existingUser.setEmail("old@example.com");
        existingUser.setVersion(2L);

        User submittedUser = new User();
        submittedUser.setId(1L);
        submittedUser.setUsername("NewUser");
        submittedUser.setEmail("NEW@example.com");

        Cache usernameCache = mock(Cache.class);
        Cache emailCache = mock(Cache.class);
        when(userRepository.findById(1L)).thenReturn(Optional.of(existingUser));
        when(cacheManager.getCache(com.codeorganizer.config.CacheNames.USER_PROFILES_BY_USERNAME))
                .thenReturn(usernameCache);
        when(cacheManager.getCache(com.codeorganizer.config.CacheNames.USER_PROFILES_BY_EMAIL))
                .thenReturn(emailCache);

        userService.updateUser(submittedUser, 2L);

        verify(usernameCache).evict("olduser");
        verify(usernameCache).evict("newuser");
        verify(emailCache).evict("old@example.com");
        verify(emailCache).evict("new@example.com");
    }

    @Test
    void updateUser_WhenExpectedVersionIsStale_RejectsBeforeSaving() {
        user.setVersion(2L);
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> userService.updateUser(user, 1L))
                .isInstanceOf(ConflictException.class)
                .hasMessage("Profile was changed by another request. Refresh and try again.");

        verify(userRepository, never()).flush();
    }

    @Test
    void isUsernameAvailable_Available() {
        when(userRepository.findByUsernameIgnoreCase("newuser")).thenReturn(Optional.empty());

        boolean result = userService.isUsernameAvailable("newuser");

        assertThat(result).isTrue();
    }

    @Test
    void isUsernameAvailable_NotAvailable() {
        when(userRepository.findByUsernameIgnoreCase("testuser")).thenReturn(Optional.of(user));

        boolean result = userService.isUsernameAvailable("testuser");

        assertThat(result).isFalse();
    }

    @Test
    void getUserByEmailOrThrow_Success() {
        when(userRepository.findByEmail("test@example.com")).thenReturn(Optional.of(user));

        User result = userService.getUserByEmailOrThrow("test@example.com");

        assertThat(result).isEqualTo(user);
    }

    @Test
    void getUserByEmailOrThrow_NotFound_ThrowsException() {
        when(userRepository.findByEmail("notfound@example.com")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> userService.getUserByEmailOrThrow("notfound@example.com"))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void searchUsers_Success() {
        List<User> users = Arrays.asList(user);
        when(userRepository.searchUsers(eq("test"), any(PageRequest.class))).thenReturn(users);

        List<User> result = userService.searchUsers("test", PageRequest.of(0, 10));

        assertThat(result).hasSize(1);
        assertThat(result.get(0)).isEqualTo(user);
    }

    @Test
    void searchUsers_ShortQuery_ThrowsException() {
        assertThatThrownBy(() -> userService.searchUsers("a", PageRequest.of(0, 10)))
                .isInstanceOf(BusinessException.class)
                .hasMessage("Search query must be at least 2 characters long");
    }
}
