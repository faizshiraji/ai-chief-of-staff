package com.stardust.assistant.settings.claude;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/settings/claude")
@RequiredArgsConstructor
@Tag(name = "Claude Settings", description = "Configure Anthropic Claude API for message analysis")
public class ClaudeSettingsController {

    private final ClaudeSettingsService settingsService;

    @GetMapping
    @Operation(summary = "Get Claude API settings (key is never returned)")
    public ClaudeSettingsDto get() {
        return settingsService.getDto();
    }

    @PutMapping
    @Operation(summary = "Save Claude API settings")
    public ClaudeSettingsDto save(@RequestBody ClaudeSettingsRequest request) {
        return settingsService.save(request);
    }

    @PostMapping("/test")
    @Operation(summary = "Test Claude API connection")
    public Map<String, Object> test(@RequestBody(required = false) ClaudeSettingsRequest request) {
        return settingsService.testConnection(request);
    }
}
