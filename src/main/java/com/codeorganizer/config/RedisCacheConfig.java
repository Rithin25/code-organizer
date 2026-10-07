package com.codeorganizer.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.cache.RedisCacheManagerBuilderCustomizer;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.cache.RedisCacheConfiguration;

import java.time.Duration;

@Configuration
@EnableCaching
public class RedisCacheConfig {

    private static final String CACHE_PREFIX = "code-organizer:cache:";

    @Bean
    RedisCacheManagerBuilderCustomizer redisCacheManagerBuilderCustomizer(
            @Value("${app.cache.profile-ttl:10m}") Duration profileTtl,
            @Value("${app.cache.unread-count-ttl:30s}") Duration unreadCountTtl) {
        return builder -> builder
                .transactionAware()
                .withCacheConfiguration(
                        CacheNames.USER_PROFILES_BY_USERNAME,
                        configuration(profileTtl))
                .withCacheConfiguration(
                        CacheNames.USER_PROFILES_BY_EMAIL,
                        configuration(profileTtl))
                .withCacheConfiguration(
                        CacheNames.UNREAD_NOTIFICATION_COUNTS,
                        configuration(unreadCountTtl));
    }

    private RedisCacheConfiguration configuration(Duration ttl) {
        return RedisCacheConfiguration.defaultCacheConfig()
                .entryTtl(ttl)
                .disableCachingNullValues()
                .computePrefixWith(cacheName -> CACHE_PREFIX + cacheName + "::");
    }
}
