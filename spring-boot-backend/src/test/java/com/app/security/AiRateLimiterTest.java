package com.app.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;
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
}
