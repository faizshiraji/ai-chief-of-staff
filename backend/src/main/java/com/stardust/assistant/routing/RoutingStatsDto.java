package com.stardust.assistant.routing;

import lombok.Data;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Data
public class RoutingStatsDto {
    private int days;
    private List<DayRow> daysSeries = new ArrayList<>();
    private Map<String, Long> totalsByRoutedTo = new LinkedHashMap<>();
    private BigDecimal totalLlmCostUsd = BigDecimal.ZERO;
    private AgreementStats agreement;

    @Data
    public static class DayRow {
        private String day;
        private Map<String, Long> byRoutedTo = new LinkedHashMap<>();
        private BigDecimal llmCostUsd = BigDecimal.ZERO;
        private Long shadowCompared;
        private Long shadowUrgencyAgree;
        private Long shadowActionAgree;
    }

    @Data
    public static class AgreementStats {
        private long compared;
        private long urgencyAgree;
        private long actionAgree;
        private double urgencyRate;
        private double actionRate;
    }
}
