package com.app.security;

import java.time.Duration;
import java.time.Instant;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedDeque;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

@Component
public class AiRateLimiter {
    private static final int MAX_REQUESTS_PER_MINUTE = 10;
    private static final long WINDOW_MILLIS = Duration.ofMinutes(1).toMillis();
    private static final String REDIS_KEY_PREFIX = "taskflow:ai-rate-limit:user:";
    private static final RedisScript<Long> REDIS_RATE_LIMIT_SCRIPT = new DefaultRedisScript<>("""
            local window = tonumber(ARGV[1])
            local limit = tonumber(ARGV[2])
            local time = redis.call('TIME')
            local now = tonumber(time[1]) * 1000 + math.floor(tonumber(time[2]) / 1000)
            local cutoff = now - window
            redis.call('ZREMRANGEBYSCORE', KEYS[1], '-inf', cutoff - 1)
            if redis.call('ZCARD', KEYS[1]) >= limit then
              return 0
            end
            redis.call('ZADD', KEYS[1], now, ARGV[3])
            redis.call('PEXPIRE', KEYS[1], window)
            return 1
            """, Long.class);

    private final ConcurrentHashMap<Long, Deque<Instant>> requestLog = new ConcurrentHashMap<>();
    private final StringRedisTemplate redisTemplate;
    private final boolean useRedis;

    @Autowired
    public AiRateLimiter(
            StringRedisTemplate redisTemplate,
            @Value("${app.ai-rate-limiter.backend:memory}") String backend) {
        this.redisTemplate = redisTemplate;
        this.useRedis = switch (backend.toLowerCase(Locale.ROOT)) {
            case "memory" -> false;
            case "redis" -> true;
            default -> throw new IllegalArgumentException(
                    "AI_RATE_LIMITER_BACKEND must be either memory or redis.");
        };
    }

    AiRateLimiter() {
        this(null, "memory");
    }

    public void checkRateLimit(Long userId) {
        if (useRedis) {
            checkRedisRateLimit(userId);
            return;
        }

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

    private void checkRedisRateLimit(Long userId) {
        Long allowed = redisTemplate.execute(
                REDIS_RATE_LIMIT_SCRIPT,
                List.of(REDIS_KEY_PREFIX + userId),
                Long.toString(WINDOW_MILLIS),
                Integer.toString(MAX_REQUESTS_PER_MINUTE),
                UUID.randomUUID().toString());
        if (allowed == null) {
            throw new IllegalStateException("Redis did not return an AI rate-limit decision.");
        }
        if (allowed != 1L) {
            throw new ResponseStatusException(
                    HttpStatus.TOO_MANY_REQUESTS,
                    "AI rate limit exceeded. Maximum 10 requests per minute.");
        }
    }
}
