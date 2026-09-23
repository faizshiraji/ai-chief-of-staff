package com.stardust.assistant.connector.jira;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class JiraPersonProjectsStatsService {

    private final JiraIssueRepository issueRepository;

    public JiraPersonProjectsResponse build(String assignee, boolean excludeDone) {
        if (assignee == null || assignee.isBlank()) {
            throw new IllegalArgumentException("assignee is required");
        }
        String key = assignee.trim();

        List<JiraIssue> issues = issueRepository.findByAssignee(key);
        Map<String, long[]> byProject = new LinkedHashMap<>(); // open, done
        String displayName = null;

        for (JiraIssue issue : issues) {
            boolean done = issue.isDone();
            if (excludeDone && done) continue;

            if (displayName == null) {
                if ("__unassigned__".equals(key)) {
                    displayName = "(Unassigned)";
                } else if (issue.getAssigneeDisplayName() != null && !issue.getAssigneeDisplayName().isBlank()) {
                    displayName = issue.getAssigneeDisplayName().trim();
                } else {
                    displayName = key;
                }
            }

            String project = issue.getProjectKey() != null && !issue.getProjectKey().isBlank()
                ? issue.getProjectKey()
                : "?";
            long[] counts = byProject.computeIfAbsent(project, k -> new long[2]);
            if (done) counts[1]++;
            else counts[0]++;
        }

        if (displayName == null) {
            displayName = "__unassigned__".equals(key) ? "(Unassigned)" : key;
        }

        List<JiraPersonProjectsResponse.ProjectRow> rows = new ArrayList<>();
        long totalOpen = 0;
        long totalDone = 0;
        for (Map.Entry<String, long[]> e : byProject.entrySet()) {
            long open = e.getValue()[0];
            long done = e.getValue()[1];
            totalOpen += open;
            totalDone += done;
            rows.add(new JiraPersonProjectsResponse.ProjectRow(
                e.getKey(), projectLabel(e.getKey()), open, done
            ));
        }
        rows.sort(Comparator
            .comparingLong(JiraPersonProjectsResponse.ProjectRow::getTotal).reversed()
            .thenComparing(r -> r.getProjectKey().toLowerCase(Locale.ROOT)));

        JiraPersonProjectsResponse response = new JiraPersonProjectsResponse();
        response.setAssignee(key);
        response.setAssigneeDisplayName(displayName);
        response.setExcludeDone(excludeDone);
        response.setProjects(rows);
        JiraPersonProjectsResponse.Totals totals = new JiraPersonProjectsResponse.Totals();
        totals.setOpen(totalOpen);
        totals.setDone(totalDone);
        totals.setTotal(totalOpen + totalDone);
        response.setTotals(totals);
        return response;
    }

    private static String projectLabel(String key) {
        if ("DO".equalsIgnoreCase(key)) return "DO · MiME Connect";
        return key;
    }
}
