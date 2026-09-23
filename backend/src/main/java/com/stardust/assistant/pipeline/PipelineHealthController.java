package com.stardust.assistant.pipeline;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class PipelineHealthController {

    private final PipelineHealthService pipelineHealthService;
    private final AdminRequeueService adminRequeueService;
    private final com.stardust.assistant.routing.RoutingStatsService routingStatsService;
    private final com.stardust.assistant.routing.ForceAnalyzeService forceAnalyzeService;
    private final com.stardust.assistant.routing.MlModelAdminService mlModelAdminService;

    @GetMapping("/pipeline-health")
    public PipelineHealthDto pipelineHealth() {
        return pipelineHealthService.getHealth();
    }

    @GetMapping("/routing-stats")
    public com.stardust.assistant.routing.RoutingStatsDto routingStats(
        @RequestParam(defaultValue = "30") int days
    ) {
        return routingStatsService.stats(days);
    }

    @PostMapping("/requeue")
    public AdminRequeueReport requeue(
        @RequestParam(defaultValue = "ALL") String source,
        @RequestParam(required = false) String statuses,
        @RequestParam(defaultValue = "14") int sinceDays,
        @RequestParam(defaultValue = "20") int limit,
        @RequestParam(defaultValue = "true") boolean dryRun
    ) {
        return adminRequeueService.requeue(source, statuses, sinceDays, limit, dryRun);
    }

    @PostMapping("/mark-backlog")
    public AdminRequeueReport markBacklog(
        @RequestParam(defaultValue = "14") int olderThanDays,
        @RequestParam(defaultValue = "true") boolean dryRun
    ) {
        return adminRequeueService.markBacklog(olderThanDays, dryRun);
    }

    @PostMapping("/force-analyze")
    public com.stardust.assistant.dto.AiAnalysisResult forceAnalyze(
        @RequestParam String source,
        @RequestParam Long id
    ) {
        return forceAnalyzeService.forceAnalyze(source, id);
    }

    @PostMapping("/ml-models/{version}/activate")
    public com.stardust.assistant.routing.MlModel activateModel(@PathVariable String version) {
        return mlModelAdminService.activate(version);
    }

    @PostMapping("/ml-models/train")
    public String trainModel() {
        return mlModelAdminService.triggerTrain();
    }
}
