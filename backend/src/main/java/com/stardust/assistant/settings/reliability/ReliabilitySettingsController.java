package com.stardust.assistant.settings.reliability;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/settings/reliability")
@RequiredArgsConstructor
@Tag(name = "Reliability Settings", description = "Fail-safe modes and connector health alerts")
public class ReliabilitySettingsController {

    private final ReliabilitySettingsService reliabilitySettingsService;

    @GetMapping
    @Operation(summary = "Get reliability settings")
    public ReliabilitySettingsDto get() {
        return reliabilitySettingsService.getDto();
    }

    @PutMapping
    @Operation(summary = "Save reliability settings")
    public ReliabilitySettingsDto save(@RequestBody ReliabilitySettingsRequest request) {
        return reliabilitySettingsService.save(request);
    }
}
