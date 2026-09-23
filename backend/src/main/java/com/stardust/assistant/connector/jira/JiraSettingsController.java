package com.stardust.assistant.connector.jira;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/settings/jira")
@RequiredArgsConstructor
@Tag(name = "Jira Settings", description = "Configure Jira Cloud connection and sync")
public class JiraSettingsController {

    private final JiraSettingsService settingsService;
    private final JiraSyncService syncService;

    @GetMapping
    @Operation(summary = "Get Jira settings (token is never returned)")
    public JiraSettingsDto get() {
        return settingsService.getDto();
    }

    @PutMapping
    @Operation(summary = "Save Jira settings")
    public JiraSettingsDto save(@RequestBody JiraSettingsRequest request) {
        return settingsService.save(request);
    }

    @PostMapping("/test")
    @Operation(summary = "Test Jira Cloud connection")
    public Map<String, Object> test(@RequestBody(required = false) JiraSettingsRequest request) {
        return settingsService.testConnection(request);
    }

    @PostMapping("/sync")
    @Operation(summary = "Sync open Jira issues now")
    public JiraSyncService.SyncResult sync() {
        return syncService.syncNow();
    }
}
