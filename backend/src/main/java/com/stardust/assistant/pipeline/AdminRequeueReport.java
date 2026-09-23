package com.stardust.assistant.pipeline;

import lombok.Data;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Data
public class AdminRequeueReport {
    private boolean dryRun;
    private String action;
    private String source;
    private List<String> statuses = new ArrayList<>();
    private Integer sinceDays;
    private Integer olderThanDays;
    private Integer limit;
    private int matchedCount;
    private int wouldAffectCount;
    private int affectedCount;
    private BigDecimal avgCostUsd = BigDecimal.ZERO;
    private BigDecimal estimatedCostUsd = BigDecimal.ZERO;
    private String message;
    private Map<String, Integer> byStatus = new LinkedHashMap<>();
    private Map<String, Integer> bySource = new LinkedHashMap<>();
}
