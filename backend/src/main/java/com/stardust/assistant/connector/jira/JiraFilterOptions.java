package com.stardust.assistant.connector.jira;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

@Data
public class JiraFilterOptions {
    private List<String> projects = new ArrayList<>();
    private List<String> statuses = new ArrayList<>();
    private List<AssigneeOption> assignees = new ArrayList<>();

    @Data
    public static class AssigneeOption {
        private String displayName;
        private String email;
        private long openCount;

        public AssigneeOption() {}

        public AssigneeOption(String displayName, String email, long openCount) {
            this.displayName = displayName;
            this.email = email;
            this.openCount = openCount;
        }
    }
}
