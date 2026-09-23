package com.stardust.assistant.task;

import lombok.Data;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Data
public class TaskPageResponse {
    private List<Task> items;
    private long totalElements;
    private int totalPages;
    private int page;
    private int size;
    private Map<String, Long> counts = new LinkedHashMap<>();
}
