package com.stardust.assistant.settings.fcm;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/settings/fcm")
@RequiredArgsConstructor
@Tag(name = "FCM Settings", description = "Configure Firebase Cloud Messaging for browser push")
public class FcmSettingsController {

    private final FcmSettingsService settingsService;

    @GetMapping
    @Operation(summary = "Get FCM settings (service account JSON is never returned)")
    public FcmSettingsDto get() {
        return settingsService.getDto();
    }

    @GetMapping("/web-config")
    @Operation(summary = "Public web client config for browser FCM registration")
    public FcmWebConfigDto webConfig() {
        return settingsService.getWebConfig();
    }

    @PutMapping
    @Operation(summary = "Save FCM settings")
    public FcmSettingsDto save(@RequestBody FcmSettingsRequest request) {
        return settingsService.save(request);
    }

    @PostMapping("/test")
    @Operation(summary = "Reinitialize FCM and send test push if devices registered")
    public Map<String, Object> test(@RequestBody(required = false) FcmSettingsRequest request) {
        return settingsService.test(request);
    }
}
