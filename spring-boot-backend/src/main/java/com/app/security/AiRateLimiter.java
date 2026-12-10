package com.app.security;

import java.time.Duration;
import java.time.Instant;
import java.util.Deque;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedDeque;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

@Component
public class AiRateLimiter {
    private static final int MAX_REQUESTS_PER_MINUTE = 10;

    private final ConcurrentHashMap<Long, Deque<Instant>> requestLog = new ConcurrentHashMap<>();

    public void checkRateLimit(Long userId) {
        Instant now = Instant.now();
        Instant oneMinuteAgo = now.minus(Duration.ofMinutes(1));
        Deque<Instant> timestamps = requestLog.computeIfAbsent(userId, ignored -> new ConcurrentLinkedDeque<>());
        synchronized (timestamps) {
            while (!timestamps.isEmpty() && timestamps.peekFirst().isBefore(oneMinuteAgo)) {
                timestamps.removeFirst();
            }
            if (timestamps.size() >= MAX_REQUESTS_PER_MINUTE) {
                throw new ResponseStatusException(
                        HttpStatus.TOO_MANY_REQUESTS,
                        "AI rate limit exceeded. Maximum 10 requests per minute.");
            }
            timestamps.addLast(now);
        }
    }
}
