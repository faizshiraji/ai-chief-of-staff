package com.stardust.assistant.settings.cost;

import com.stardust.assistant.cost.CostTrackingService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/settings/cost")
@RequiredArgsConstructor
@Tag(name = "Cost Settings", description = "API cost limits and alerts")
public class CostSettingsController {

    private final CostSettingsService costSettingsService;
    private final CostTrackingService costTrackingService;

    @GetMapping
    @Operation(summary = "Get cost limit settings")
    public CostSettingsDto get() {
        return costSettingsService.getDto();
    }

    @PutMapping
    @Operation(summary = "Save cost limit settings")
    public CostSettingsDto save(@RequestBody CostSettingsRequest request) {
        return costSettingsService.save(request);
    }

    @GetMapping("/stats")
    @Operation(summary = "Current spend vs limits")
    public Map<String, Object> stats() {
        return costTrackingService.stats();
    }
}
