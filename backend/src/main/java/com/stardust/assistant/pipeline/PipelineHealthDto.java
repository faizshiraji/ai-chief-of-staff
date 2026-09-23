package com.stardust.assistant.pipeline;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Data
public class PipelineHealthDto {
    private LocalDateTime checkedAt;
    private String timezone;
    private boolean enabled;
    private boolean overallOk;
    private List<Check> checks = new ArrayList<>();

    @Data
    public static class Check {
        private String key;
        private String label;
        private boolean ok;
        private boolean alert;
        private Map<String, Object> values = new LinkedHashMap<>();
        private LocalDateTime lastAlertSentAt;
    }
}
