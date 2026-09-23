package com.stardust.assistant.task;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

@Data
public class BulkTaskResult {
    private int requested;
    private int succeeded;
    private int failed;
    private List<Long> succeededIds = new ArrayList<>();
    private List<BulkTaskFailure> failures = new ArrayList<>();

    @Data
    public static class BulkTaskFailure {
        private Long taskId;
        private String reason;
    }
}
