package com.stardust.assistant.connector.jira;

import lombok.Data;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Data
public class JiraIssuePageResponse {
    private List<JiraIssue> items;
    private long totalElements;
    private int totalPages;
    private int page;
    private int size;
    private Map<String, Long> countsByStatus = new LinkedHashMap<>();
    private Map<String, Long> countsByProject = new LinkedHashMap<>();
}
