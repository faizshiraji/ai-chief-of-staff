package com.stardust.assistant.connector.exchange;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/settings/exchange")
@RequiredArgsConstructor
@Tag(name = "Exchange Settings", description = "Configure Exchange mailbox with email, password, and IMAP server")
public class ExchangeSettingsController {

    private final ExchangeSettingsService settingsService;

    @GetMapping
    @Operation(summary = "Get Exchange settings", description = "Returns server config (password is never returned)")
    public ExchangeSettingsDto getSettings() {
        return settingsService.getDto();
    }

    @PutMapping
    @Operation(summary = "Save Exchange settings", description = "Save credentials and IMAP server. Leave password blank to keep existing.")
    public ExchangeSettingsDto saveSettings(@RequestBody ExchangeSettingsRequest request) {
        return settingsService.save(request);
    }

    @PostMapping("/test")
    @Operation(summary = "Test Exchange connection", description = "Verify EWS and/or IMAP login with provided or saved credentials")
    public Map<String, Object> testConnection(@RequestBody ExchangeSettingsRequest request) {
        return settingsService.testConnectionDetailed(request);
    }
}
