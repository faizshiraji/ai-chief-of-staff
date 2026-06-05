package com.stardust.assistant.connector;

import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
@ConditionalOnMissingBean(RedisMessageDedupService.class)
public class InMemoryMessageDedupService implements MessageDedupService {

    private final Map<String, Instant> processed = new ConcurrentHashMap<>();

    @Override
    public boolean isProcessed(String messageKey) {
        Instant expiresAt = processed.get(messageKey);
        if (expiresAt == null) return false;
        if (expiresAt.isBefore(Instant.now())) {
            processed.remove(messageKey);
            return false;
        }
        return true;
    }

    @Override
    public void markProcessed(String messageKey, long ttlDays) {
        processed.put(messageKey, Instant.now().plusSeconds(ttlDays * 86400));
    }
}
