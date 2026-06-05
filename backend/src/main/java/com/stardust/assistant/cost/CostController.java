package com.stardust.assistant.cost;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/cost")
@RequiredArgsConstructor
@Tag(name = "Cost", description = "API usage and cost statistics")
public class CostController {

    private final CostTrackingService costTrackingService;

    @GetMapping("/stats")
    @Operation(summary = "Today's API usage and cost vs limits")
    public Map<String, Object> stats() {
        return costTrackingService.stats();
    }
}
