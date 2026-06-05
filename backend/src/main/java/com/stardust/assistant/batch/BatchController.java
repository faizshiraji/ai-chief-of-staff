package com.stardust.assistant.batch;

import com.stardust.assistant.ai.DeferredAnalysisService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/batch")
@RequiredArgsConstructor
@Tag(name = "Batch", description = "Batch analyze all source data, refresh profile/cache, report actions")
public class BatchController {

    private final BatchOrchestrationService batchOrchestrationService;
    private final DeferredAnalysisService deferredAnalysisService;

    @PostMapping("/run")
    @Operation(summary = "Run batch: cache warmup, memory refresh, deferred queue, re-analyze pending messages")
    public BatchRunReport run(
        @RequestParam(defaultValue = "50") int limit,
        @RequestParam(defaultValue = "false") boolean reanalyzeAll
    ) {
        int safeLimit = Math.max(1, Math.min(limit, 200));
        return batchOrchestrationService.run(safeLimit, reanalyzeAll);
    }

    @GetMapping("/status")
    @Operation(summary = "Deferred queue and batch readiness stats")
    public Map<String, Object> status() {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("deferredQueue", deferredAnalysisService.queueStats());
        body.put("ready", true);
        return body;
    }
}
