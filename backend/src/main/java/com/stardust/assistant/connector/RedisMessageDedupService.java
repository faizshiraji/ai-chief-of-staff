package com.stardust.assistant.connector;

import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.util.concurrent.TimeUnit;

@Service
@ConditionalOnProperty(name = "app.redis.enabled", havingValue = "true")
@RequiredArgsConstructor
public class RedisMessageDedupService implements MessageDedupService {

    private final StringRedisTemplate redisTemplate;

    @Override
    public boolean isProcessed(String messageKey) {
        return Boolean.TRUE.equals(redisTemplate.hasKey(messageKey));
    }

    @Override
    public void markProcessed(String messageKey, long ttlDays) {
        redisTemplate.opsForValue().set(messageKey, "processed", ttlDays, TimeUnit.DAYS);
    }
}
