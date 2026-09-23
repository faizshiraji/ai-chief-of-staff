package com.stardust.assistant.connector.jira;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

@Data
public class JiraPersonProjectsResponse {
    private String assignee;
    private String assigneeDisplayName;
    private boolean excludeDone;
    private List<ProjectRow> projects = new ArrayList<>();
    private Totals totals = new Totals();

    @Data
    public static class ProjectRow {
        private String projectKey;
        private String label;
        private long open;
        private long done;
        private long total;

        public ProjectRow() {}

        public ProjectRow(String projectKey, String label, long open, long done) {
            this.projectKey = projectKey;
            this.label = label;
            this.open = open;
            this.done = done;
            this.total = open + done;
        }
    }

    @Data
    public static class Totals {
        private long open;
        private long done;
        private long total;
    }
}
