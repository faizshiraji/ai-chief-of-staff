package com.stardust.assistant.notification;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.Map;

@RestController
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
@Tag(name = "Notifications", description = "FCM device token registration")
public class DeviceTokenController {

    private final DeviceTokenRepository deviceTokenRepository;

    @PostMapping("/register-token")
    @Operation(summary = "Register browser FCM token")
    public Map<String, Object> registerToken(@RequestBody Map<String, String> body) {
        String token = body.get("token");
        if (token == null || token.isBlank()) {
            return Map.of("success", false, "message", "Token required");
        }

        DeviceToken record = deviceTokenRepository.findByToken(token).orElse(new DeviceToken());
        record.setToken(token);
        record.setUserAgent(body.get("userAgent"));
        record.setActive(true);
        record.setLastUsedAt(LocalDateTime.now());
        if (record.getCreatedAt() == null) {
            record.setCreatedAt(LocalDateTime.now());
        }
        deviceTokenRepository.save(record);

        return Map.of("success", true);
    }
}
