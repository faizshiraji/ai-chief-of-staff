package com.stardust.assistant.cache;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Two-tier cache: Redis when enabled, otherwise in-process TTL map.
 * Used for contact lists, user prefs snippets, and per-contact memory briefs.
 */
@Service
@Slf4j
public class AppCacheService {

    @Value("${app.redis.enabled:false}")
    private boolean redisEnabled;

    @Value("${app.cache.default-ttl-minutes:10}")
    private int defaultTtlMinutes;

    private final StringRedisTemplate redisTemplate;
    private final ConcurrentHashMap<String, LocalEntry> local = new ConcurrentHashMap<>();

    public AppCacheService(@Autowired(required = false) StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    public Optional<String> get(String key) {
        if (redisEnabled && redisTemplate != null) {
            try {
                String value = redisTemplate.opsForValue().get(key);
                return Optional.ofNullable(value);
            } catch (Exception e) {
                log.debug("Redis get failed for {}: {}", key, e.getMessage());
            }
        }
        LocalEntry entry = local.get(key);
        if (entry == null || entry.isExpired()) {
            local.remove(key);
            return Optional.empty();
        }
        return Optional.of(entry.value);
    }

    public void put(String key, String value, Duration ttl) {
        Duration effective = ttl != null ? ttl : Duration.ofMinutes(defaultTtlMinutes);
        if (redisEnabled && redisTemplate != null) {
            try {
                redisTemplate.opsForValue().set(key, value, effective);
                return;
            } catch (Exception e) {
                log.debug("Redis put failed for {}: {}", key, e.getMessage());
            }
        }
        local.put(key, new LocalEntry(value, Instant.now().plus(effective)));
    }

    public void put(String key, String value) {
        put(key, value, Duration.ofMinutes(defaultTtlMinutes));
    }

    public void evict(String key) {
        if (redisEnabled && redisTemplate != null) {
            try {
                redisTemplate.delete(key);
            } catch (Exception e) {
                log.debug("Redis evict failed for {}: {}", key, e.getMessage());
            }
        }
        local.remove(key);
    }

    public void evictPrefix(String prefix) {
        if (redisEnabled && redisTemplate != null) {
            try {
                var keys = redisTemplate.keys(prefix + "*");
                if (keys != null && !keys.isEmpty()) {
                    redisTemplate.delete(keys);
                }
            } catch (Exception e) {
                log.debug("Redis prefix evict failed for {}: {}", prefix, e.getMessage());
            }
        }
        local.keySet().removeIf(k -> k.startsWith(prefix));
    }

    private record LocalEntry(String value, Instant expiresAt) {
        boolean isExpired() {
            return Instant.now().isAfter(expiresAt);
        }
    }
}
