package com.stardust.assistant.connector.jira;

import com.stardust.assistant.contact.Contact;
import com.stardust.assistant.task.Task;
import com.stardust.assistant.task.TaskRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Service
@RequiredArgsConstructor
@Slf4j
public class JiraSyncService {

    private static final Set<String> TEAM_RELATIONSHIPS = Set.of("team", "peer", "junior");

    private final JiraSettingsService settingsService;
    private final JiraApiClient apiClient;
    private final JiraIssueRepository issueRepository;
    private final JiraContactMapper contactMapper;
    private final TaskRepository taskRepository;

    public record SyncResult(int synced, int created, int updated, int tasksLinked) {}

    @Transactional
    public SyncResult syncNow() {
        JiraSettings settings = settingsService.getActiveSettings();
        if (settings == null) {
            throw new IllegalStateException("Jira is not configured or disabled");
        }

        String jql = buildJql(settings);
        try {
            List<JiraApiClient.ParsedIssue> parsed = apiClient.searchOpenIssues(settings, jql);
            int created = 0;
            int updated = 0;
            int tasksLinked = 0;

            for (JiraApiClient.ParsedIssue p : parsed) {
                JiraIssue issue = issueRepository.findByIssueKey(p.issueKey()).orElse(null);
                boolean isNew = issue == null;
                if (isNew) {
                    issue = new JiraIssue();
                    issue.setIssueKey(p.issueKey());
                    created++;
                } else {
                    updated++;
                }

                applyParsed(issue, p);
                Long assigneeContactId = contactMapper.mapAssignee(p.assigneeAccountId(), p.assigneeEmail())
                    .map(Contact::getId)
                    .orElse(null);
                issue.setAssigneeContactId(assigneeContactId);

                issue.setSyncedAt(LocalDateTime.now());
                issue = issueRepository.save(issue);

                Task task = upsertTask(settings, issue);
                if (task != null) {
                    issue.setTaskId(task.getId());
                    issueRepository.save(issue);
                    tasksLinked++;
                }
            }

            settings.setLastSyncAt(LocalDateTime.now());
            settings.setLastError(null);
            settingsService.saveEntity(settings);

            log.info("Jira sync complete: {} issues ({} new, {} updated, {} tasks)", parsed.size(), created, updated, tasksLinked);
            return new SyncResult(parsed.size(), created, updated, tasksLinked);
        } catch (Exception e) {
            log.error("Jira sync failed: {}", e.getMessage());
            settings.setLastError(e.getMessage());
            settingsService.saveEntity(settings);
            throw new IllegalStateException("Jira sync failed: " + e.getMessage(), e);
        }
    }

    private Task upsertTask(JiraSettings settings, JiraIssue issue) {
        Optional<Task> existingByKey = taskRepository.findByJiraIssueKey(issue.getIssueKey());
        Optional<Task> existingBySource = taskRepository.findByMessageRecordIdAndMessageSource(issue.getId(), "JIRA");
        Task task = existingByKey.or(() -> existingBySource).orElse(null);

        if (task != null && ("DISMISSED".equals(task.getStatus()) || "COMPLETED".equals(task.getStatus()))) {
            if (!issue.isDone()) return task;
        }

        if (task == null) {
            task = new Task();
            task.setMessageSource("JIRA");
            task.setMessageRecordId(issue.getId());
            task.setCreatedAt(LocalDateTime.now());
        }

        task.setJiraIssueKey(issue.getIssueKey());
        task.setTitle("[" + issue.getIssueKey() + "] " + nullToEmpty(issue.getSummary()));
        task.setActionDetail(buildActionDetail(issue));
        task.setSourceReceivedAt(issue.getJiraUpdatedAt());
        task.setSourceSenderName(issue.getAssigneeDisplayName());
        task.setSourceSenderIdentifier(issue.getAssigneeEmail());

        if (issue.getAssigneeContactId() != null) {
            task.setSourceContactId(issue.getAssigneeContactId());
        }

        if (issue.isDone()) {
            task.setStatus("COMPLETED");
            if (task.getCompletedAt() == null) task.setCompletedAt(LocalDateTime.now());
        } else if (isMyIssue(settings, issue)) {
            task.setStatus("PENDING");
            task.setDelegateContactId(null);
        } else {
            task.setStatus("SENT");
            task.setDelegateContactId(issue.getAssigneeContactId());
        }

        if (issue.getDueDate() != null && issue.getDueDate().isBefore(LocalDate.now().plusDays(1))) {
            task.setUrgency("HIGH");
        } else if (isStale(settings, issue)) {
            task.setUrgency("MEDIUM");
        }

        return taskRepository.save(task);
    }

    private void applyParsed(JiraIssue issue, JiraApiClient.ParsedIssue p) {
        issue.setIssueId(p.issueId());
        issue.setProjectKey(p.projectKey());
        issue.setSummary(p.summary());
        issue.setStatus(p.status());
        issue.setStatusCategory(p.statusCategory());
        issue.setPriority(p.priority());
        issue.setIssueType(p.issueType());
        issue.setAssigneeAccountId(p.assigneeAccountId());
        issue.setAssigneeEmail(p.assigneeEmail());
        issue.setAssigneeDisplayName(p.assigneeDisplayName());
        issue.setDueDate(p.dueDate());
        issue.setJiraCreatedAt(p.jiraCreatedAt());
        issue.setJiraUpdatedAt(p.jiraUpdatedAt());
        issue.setLastCommentAt(p.lastCommentAt());
        issue.setLastCommentPreview(p.lastCommentPreview());
        issue.setJiraUrl(p.jiraUrl());
    }

    private boolean isMyIssue(JiraSettings settings, JiraIssue issue) {
        String myEmail = settings.getMyAccountEmail();
        if (myEmail == null || myEmail.isBlank()) {
            myEmail = settings.getAccountEmail();
        }
        if (myEmail == null || issue.getAssigneeEmail() == null) return false;
        return myEmail.equalsIgnoreCase(issue.getAssigneeEmail().trim());
    }

    public boolean isStale(JiraSettings settings, JiraIssue issue) {
        if (issue.isDone()) return false;
        LocalDateTime ref = issue.getLastCommentAt() != null ? issue.getLastCommentAt() : issue.getJiraUpdatedAt();
        if (ref == null) return false;
        long days = ChronoUnit.DAYS.between(ref.toLocalDate(), LocalDate.now());
        return days >= settings.getStaleDays();
    }

    public boolean isDueTodayOrOverdue(JiraIssue issue) {
        if (issue.getDueDate() == null || issue.isDone()) return false;
        return !issue.getDueDate().isAfter(LocalDate.now());
    }

    public boolean isTeamFollowUp(JiraSettings settings, JiraIssue issue, Contact assignee) {
        if (issue.isDone() || assignee == null) return false;
        if (!TEAM_RELATIONSHIPS.contains(normalizeRelationship(assignee.getRelationship()))) return false;
        if (isMyIssue(settings, issue)) return false;
        return isStale(settings, issue) || isDueTodayOrOverdue(issue);
    }

    public String buildJql(JiraSettings settings) {
        List<String> keys = Arrays.stream(nullToEmpty(settings.getProjectKeys()).split(","))
            .map(String::trim)
            .filter(s -> !s.isEmpty())
            .map(k -> "\"" + k.replace("\"", "") + "\"")
            .toList();
        if (keys.isEmpty()) {
            return "statusCategory != Done ORDER BY updated DESC";
        }
        return "project IN (" + String.join(", ", keys) + ") AND statusCategory != Done ORDER BY updated DESC";
    }

    private String buildActionDetail(JiraIssue issue) {
        StringBuilder sb = new StringBuilder();
        if (issue.getStatus() != null) sb.append(issue.getStatus());
        if (issue.getAssigneeDisplayName() != null) {
            if (!sb.isEmpty()) sb.append(" · ");
            sb.append("Assignee: ").append(issue.getAssigneeDisplayName());
        }
        if (issue.getJiraUrl() != null) {
            if (!sb.isEmpty()) sb.append("\n");
            sb.append(issue.getJiraUrl());
        }
        return sb.toString();
    }

    private static String normalizeRelationship(String relationship) {
        return relationship == null ? "" : relationship.trim().toLowerCase(Locale.ROOT);
    }

    private static String nullToEmpty(String s) {
        return s == null ? "" : s;
    }
}
