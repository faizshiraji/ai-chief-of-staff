package com.stardust.assistant.profile;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/profile/preferences")
@RequiredArgsConstructor
@Tag(name = "Profile", description = "User preferences and working style for AI")
public class UserPreferencesController {

    private final UserPreferencesService service;

    @GetMapping
    @Operation(summary = "Get user preferences")
    public UserPreferences get() {
        return service.get();
    }

    @PutMapping
    @Operation(summary = "Update user preferences")
    public UserPreferences update(@RequestBody UserPreferencesRequest request) {
        return service.update(request);
    }
}
