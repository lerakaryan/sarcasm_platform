package ru.rvp.sarcasm.core.service;

import java.util.concurrent.TimeUnit;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

/**
 * Простой счётчик запросов в Redis: INCR + EXPIRE.
 * Нужен для /api/auth/assessor-token — 10 запросов в минуту на IP,
 * чтобы нельзя было перебором адресов наплодить пользователей.
 */
@Service
public class RateLimiterService {

    private final StringRedisTemplate redis;

    public RateLimiterService(StringRedisTemplate redis) {
        this.redis = redis;
    }

    public boolean tryAcquire(String bucket, String key, int limit, long windowSeconds) {
        String redisKey = "rl:" + bucket + ":" + key;
        Long count = redis.opsForValue().increment(redisKey);
        if (count == null) {
            return true;
        }
        if (count == 1L) {
            redis.expire(redisKey, windowSeconds, TimeUnit.SECONDS);
        }
        return count <= limit;
    }
}
