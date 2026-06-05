package com.stardust.assistant.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;

/**
 * When enabling Redis, add to application-local.properties:
 * <pre>
 * app.redis.enabled=true
 * spring.autoconfigure.exclude=
 * </pre>
 * and ensure Redis is running on localhost:6379.
 */
@Configuration
@ConditionalOnProperty(name = "app.redis.enabled", havingValue = "true")
public class RedisEnableConfig {
    // RedisMessageDedupService activates via @ConditionalOnProperty when enabled.
    // Remove spring.autoconfigure.exclude for Redis* in local config to connect.
}
