package com.stardust.assistant.config;

import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.ZoneId;
import java.util.TimeZone;

@Configuration
public class TimeZoneConfig {

    @Value("${app.timezone:Asia/Dhaka}")
    private String timezoneId;

    @PostConstruct
    void setDefaultTimeZone() {
        TimeZone.setDefault(TimeZone.getTimeZone(timezoneId));
        System.setProperty("user.timezone", timezoneId);
    }

    @Bean
    ZoneId appZoneId() {
        return ZoneId.of(timezoneId);
    }
}
