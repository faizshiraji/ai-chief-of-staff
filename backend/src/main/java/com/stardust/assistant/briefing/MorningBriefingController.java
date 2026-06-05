package com.stardust.assistant.briefing;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/briefing")
@RequiredArgsConstructor
@Tag(name = "Briefing", description = "Daily morning briefing preview and manual send")
public class MorningBriefingController {

    private final MorningBriefingService morningBriefingService;

    @GetMapping
    @Operation(summary = "Preview morning briefing text")
    public Map<String, String> preview() {
        return Map.of("briefing", morningBriefingService.buildBriefing());
    }

    @PostMapping("/send")
    @Operation(summary = "Save morning briefing as draft (does not send messages)")
    public Map<String, String> sendNow() {
        morningBriefingService.sendBriefing();
        return Map.of("status", "draft_saved");
    }
}
