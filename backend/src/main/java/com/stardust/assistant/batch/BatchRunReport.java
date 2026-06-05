package com.stardust.assistant.batch;

import com.stardust.assistant.audit.AuditEvent;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Data
public class BatchRunReport {
    private String batchId;
    private LocalDateTime startedAt = LocalDateTime.now();
    private LocalDateTime finishedAt;
    private boolean success = true;
    private String message;

    private int deferredProcessed;
    private int messagesAnalyzed;
    private int messagesSkipped;
    private int messagesFailed;
    private int contactMemoriesRefreshed;
    private int draftsCreated;
    private int tasksCreated;
    private BigDecimal estimatedCostUsd = BigDecimal.ZERO;

    private Map<String, Object> cacheWarmup = new LinkedHashMap<>();
    private List<BatchActionItem> actions = new ArrayList<>();
    private List<AuditEvent> recentAudit = new ArrayList<>();

    @Data
    public static class BatchActionItem {
        private String step;
        private String entityType;
        private Long entityId;
        private String summary;
        private String detail;
        private String status;
    }
}
