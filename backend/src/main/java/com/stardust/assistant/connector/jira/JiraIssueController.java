package com.stardust.assistant.connector.jira;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/jira")
@RequiredArgsConstructor
@Tag(name = "Jira Issues", description = "Browse and filter synced Jira issues")
public class JiraIssueController {

    private static final MediaType XLSX = MediaType.parseMediaType(
        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
    );

    private final JiraIssueService issueService;
    private final JiraDoneStatsService doneStatsService;
    private final JiraWeeklyStatsService weeklyStatsService;
    private final JiraPersonProjectsStatsService personProjectsStatsService;

    @GetMapping("/issues")
    @Operation(summary = "List synced Jira issues with filters")
    public JiraIssuePageResponse list(
        @RequestParam(required = false) String project,
        @RequestParam(required = false) String status,
        @RequestParam(required = false) String assignee,
        @RequestParam(required = false) String q,
        @RequestParam(required = false, defaultValue = "updated") String dateField,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
        @RequestParam(defaultValue = "true") boolean excludeDone,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "25") int size,
        @RequestParam(defaultValue = "jiraUpdatedAt") String sortBy,
        @RequestParam(defaultValue = "desc") String sortDir
    ) {
        return issueService.list(project, status, assignee, q, dateField, from, to, excludeDone, page, size, sortBy, sortDir);
    }

    @GetMapping("/issues/export")
    @Operation(summary = "Export filtered Jira issues as Excel (.xlsx)")
    public ResponseEntity<byte[]> export(
        @RequestParam(required = false) String project,
        @RequestParam(required = false) String status,
        @RequestParam(required = false) String assignee,
        @RequestParam(required = false) String q,
        @RequestParam(required = false, defaultValue = "updated") String dateField,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
        @RequestParam(defaultValue = "true") boolean excludeDone,
        @RequestParam(defaultValue = "jiraUpdatedAt") String sortBy,
        @RequestParam(defaultValue = "desc") String sortDir
    ) throws Exception {
        byte[] body = issueService.exportXlsx(
            project, status, assignee, q, dateField, from, to, excludeDone, sortBy, sortDir
        );
        String filename = issueService.exportFilename();
        return ResponseEntity.ok()
            .contentType(XLSX)
            .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
            .body(body);
    }

    @GetMapping("/filters")
    @Operation(summary = "Filter dropdown options (projects, statuses, assignees)")
    public JiraFilterOptions filters(@RequestParam(defaultValue = "true") boolean excludeDone) {
        return issueService.filterOptions(excludeDone);
    }

    @GetMapping("/stats/done")
    @Operation(summary = "Done throughput chart data grouped by day, week, month, or year")
    public JiraDoneStatsResponse doneStats(
        @RequestParam(defaultValue = "month") String groupBy,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
        @RequestParam(required = false) String project
    ) {
        return doneStatsService.build(groupBy, from, to, project);
    }

    @GetMapping("/stats/weekly")
    @Operation(summary = "Weekly team sit-down report: KPIs, person/project/date breakdowns, discussion lists")
    public JiraWeeklyStatsResponse weeklyStats(
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
        @RequestParam(required = false) String project
    ) {
        return weeklyStatsService.build(from, to, project);
    }

    @GetMapping("/stats/person-projects")
    @Operation(summary = "Project-wise open/done counts for one assignee")
    public JiraPersonProjectsResponse personProjects(
        @RequestParam String assignee,
        @RequestParam(defaultValue = "true") boolean excludeDone
    ) {
        return personProjectsStatsService.build(assignee, excludeDone);
    }
}
