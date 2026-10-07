package com.codeorganizer.service;

import com.codeorganizer.config.CacheNames;
import com.codeorganizer.entity.User;
import com.codeorganizer.repository.NotificationRepository;
import com.codeorganizer.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.concurrent.ConcurrentMapCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.junit.jupiter.SpringExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(SpringExtension.class)
@ContextConfiguration(classes = RedisCachingIntegrationTest.CacheTestConfig.class)
class RedisCachingIntegrationTest {

    @Configuration
    @EnableCaching
    static class CacheTestConfig {

        @Bean
        UserRepository userRepository() {
            return mock(UserRepository.class);
        }

        @Bean
        NotificationRepository notificationRepository() {
            return mock(NotificationRepository.class);
        }

        @Bean
        UserService userService(UserRepository userRepository, CacheManager cacheManager) {
            return new UserService(userRepository, cacheManager);
        }

        @Bean
        NotificationService notificationService(NotificationRepository notificationRepository,
                                                UserRepository userRepository) {
            return new NotificationService(notificationRepository, userRepository);
        }

        @Bean
        CacheManager cacheManager() {
            return new ConcurrentMapCacheManager(
                    CacheNames.USER_PROFILES_BY_USERNAME,
                    CacheNames.USER_PROFILES_BY_EMAIL,
                    CacheNames.UNREAD_NOTIFICATION_COUNTS);
        }
    }

    @org.springframework.beans.factory.annotation.Autowired
    private UserRepository userRepository;

    @org.springframework.beans.factory.annotation.Autowired
    private NotificationRepository notificationRepository;

    @org.springframework.beans.factory.annotation.Autowired
    private UserService userService;

    @org.springframework.beans.factory.annotation.Autowired
    private NotificationService notificationService;

    @org.springframework.beans.factory.annotation.Autowired
    private CacheManager cacheManager;

    @BeforeEach
    void clearCachesAndMocks() {
        cacheManager.getCacheNames().forEach(name -> cacheManager.getCache(name).clear());
        reset(userRepository, notificationRepository);
    }

    @Test
    void profileLookup_IsCachedUsingNormalizedUsername() {
        User user = user(1L, "alice", "alice@example.com");
        when(userRepository.findByUsernameIgnoreCase("Alice")).thenReturn(Optional.of(user));

        assertThat(userService.getProfileByUsername("Alice").username()).isEqualTo("alice");
        assertThat(userService.getProfileByUsername(" alice ").username()).isEqualTo("alice");

        verify(userRepository, times(1)).findByUsernameIgnoreCase("Alice");
    }

    @Test
    void profileUpdate_EvictsCachedProfile() {
        User user = user(1L, "alice", "alice@example.com");
        user.setVersion(0L);
        when(userRepository.findByUsernameIgnoreCase("alice")).thenReturn(Optional.of(user));
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(userRepository.saveAndFlush(user)).thenReturn(user);

        userService.getProfileByUsername("alice");
        userService.updateUser(user, 0L);
        userService.getProfileByUsername("alice");

        verify(userRepository, times(2)).findByUsernameIgnoreCase("alice");
    }

    @Test
    void unreadCount_IsCachedAndEvictedAfterMarkLoadedRead() {
        when(notificationRepository.countByRecipientIdAndReadFalse(1L)).thenReturn(3L, 2L);
        when(notificationRepository.markAsReadByIds(org.mockito.ArgumentMatchers.eq(1L),
                org.mockito.ArgumentMatchers.eq(List.of(10L)),
                org.mockito.ArgumentMatchers.any())).thenReturn(3);

        assertThat(notificationService.getUnreadCount(1L)).isEqualTo(3L);
        assertThat(notificationService.getUnreadCount(1L)).isEqualTo(3L);
        notificationService.markLoadedAsRead(1L, List.of(10L));
        assertThat(notificationService.getUnreadCount(1L)).isEqualTo(2L);

        verify(notificationRepository, times(2)).countByRecipientIdAndReadFalse(1L);
    }

    private User user(Long id, String username, String email) {
        User user = new User();
        user.setId(id);
        user.setUsername(username);
        user.setEmail(email);
        return user;
    }
}
