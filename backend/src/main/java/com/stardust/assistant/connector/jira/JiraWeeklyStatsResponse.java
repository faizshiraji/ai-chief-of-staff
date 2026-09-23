package com.stardust.assistant.connector.jira;

import lombok.Data;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Data
public class JiraWeeklyStatsResponse {
    private String from;
    private String to;
    private String priorFrom;
    private String priorTo;
    private String project;
    private int staleDays;

    private long doneThisWeek;
    private long donePriorWeek;
    private long doneDelta;
    private long openNow;
    private long openPriorApprox;
    private long openDelta;
    private long staleOpen;
    private long overdueOpen;
    private long unassignedOpen;
    private boolean truncated;

    private List<DayBucket> daily = new ArrayList<>();
    private List<ProjectRow> byProject = new ArrayList<>();
    private List<PersonRow> byPerson = new ArrayList<>();
    private List<IssueRow> staleIssues = new ArrayList<>();
    private List<IssueRow> overdueIssues = new ArrayList<>();
    private List<Contributor> topContributors = new ArrayList<>();
    private String narrative;
    private Map<String, String> projectLabels = new LinkedHashMap<>();

    @Data
    public static class DayBucket {
        private String key;
        private String label;
        private long count;

        public DayBucket() {}

        public DayBucket(String key, String label, long count) {
            this.key = key;
            this.label = label;
            this.count = count;
        }
    }

    @Data
    public static class ProjectRow {
        private String projectKey;
        private String label;
        private long done;
        private long open;
        private long stale;
        private long overdue;
    }

    @Data
    public static class PersonRow {
        private String name;
        private long done;
        private long open;
        private long stale;
        private long overdue;
        private long total;
    }

    @Data
    public static class IssueRow {
        private String issueKey;
        private String summary;
        private String projectKey;
        private String assignee;
        private String status;
        private long daysStale;
        private String dueDate;
        private String jiraUrl;
    }

    @Data
    public static class Contributor {
        private String name;
        private long done;
    }
}
