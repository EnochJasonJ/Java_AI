package com.app.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

class AiRateLimiterTest {
    @Test
    void allowsTenRequestsAndRejectsTheEleventhForSameUser() {
        AiRateLimiter limiter = new AiRateLimiter();
        for (int request = 0; request < 10; request++) {
            limiter.checkRateLimit(42L);
        }

        ResponseStatusException exception =
                assertThrows(ResponseStatusException.class, () -> limiter.checkRateLimit(42L));

        assertEquals(HttpStatus.TOO_MANY_REQUESTS, exception.getStatusCode());
    }

    @Test
    void rateLimitIsTrackedIndependentlyForEachUser() {
        AiRateLimiter limiter = new AiRateLimiter();
        for (int request = 0; request < 10; request++) {
            limiter.checkRateLimit(42L);
        }

        limiter.checkRateLimit(43L);
    }

    @Test
    @SuppressWarnings({"unchecked", "rawtypes"})
    void redisBackendAllowsRequestsWhenTheAtomicScriptAllowsThem() {
        StringRedisTemplate redisTemplate = org.mockito.Mockito.mock(StringRedisTemplate.class);
        when(redisTemplate.execute(any(RedisScript.class), anyList(), any(Object[].class))).thenReturn(1L);
        AiRateLimiter limiter = new AiRateLimiter(redisTemplate, "redis");

        limiter.checkRateLimit(42L);

        verify(redisTemplate).execute(
                any(RedisScript.class),
                eq(List.of("taskflow:ai-rate-limit:user:42")),
                any(Object[].class));
    }

    @Test
    @SuppressWarnings({"unchecked", "rawtypes"})
    void redisBackendRejectsRequestsWhenTheAtomicScriptDeniesThem() {
        StringRedisTemplate redisTemplate = org.mockito.Mockito.mock(StringRedisTemplate.class);
        when(redisTemplate.execute(any(RedisScript.class), anyList(), any(Object[].class))).thenReturn(0L);
        AiRateLimiter limiter = new AiRateLimiter(redisTemplate, "redis");

        ResponseStatusException exception =
                assertThrows(ResponseStatusException.class, () -> limiter.checkRateLimit(42L));

        assertEquals(HttpStatus.TOO_MANY_REQUESTS, exception.getStatusCode());
    }
}
