package com.stardust.assistant.connector.jira;

import com.stardust.assistant.actioncenter.ActionItemDto;
import com.stardust.assistant.contact.Contact;
import com.stardust.assistant.contact.ContactRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class JiraFollowUpService {

    private final JiraSettingsService settingsService;
    private final JiraIssueRepository issueRepository;
    private final JiraSyncService syncService;
    private final ContactRepository contactRepository;

    public record TeamFollowUpGroup(String assigneeName, int staleCount, int dueCount, List<JiraIssue> issues) {}

    public List<JiraIssue> findMyOpenIssues() {
        JiraSettings settings = settingsService.getOrCreate();
        String myEmail = firstNonBlank(settings.getMyAccountEmail(), settings.getAccountEmail());
        if (myEmail == null || myEmail.isBlank()) return List.of();
        return issueRepository.findOpenByAssigneeEmail(myEmail);
    }

    public List<TeamFollowUpGroup> findTeamFollowUpGroups() {
        JiraSettings settings = settingsService.getOrCreate();
        if (!settingsService.isConnected()) return List.of();

        Map<Long, Contact> contactsById = contactRepository.findByActiveTrue().stream()
            .collect(Collectors.toMap(Contact::getId, c -> c, (a, b) -> a));

        Map<String, List<JiraIssue>> byAssignee = new LinkedHashMap<>();
        for (JiraIssue issue : issueRepository.findOpenWithAssigneeContact()) {
            Contact assignee = contactsById.get(issue.getAssigneeContactId());
            if (!syncService.isTeamFollowUp(settings, issue, assignee)) continue;
            String name = assignee != null && assignee.getName() != null
                ? assignee.getName()
                : nullToEmpty(issue.getAssigneeDisplayName());
            byAssignee.computeIfAbsent(name, k -> new ArrayList<>()).add(issue);
        }

        return byAssignee.entrySet().stream()
            .map(e -> {
                List<JiraIssue> issues = e.getValue();
                int stale = (int) issues.stream().filter(i -> syncService.isStale(settings, i)).count();
                int due = (int) issues.stream().filter(syncService::isDueTodayOrOverdue).count();
                return new TeamFollowUpGroup(e.getKey(), stale, due, issues);
            })
            .sorted(Comparator.comparing(TeamFollowUpGroup::assigneeName))
            .toList();
    }

    public List<ActionItemDto> buildActionItems() {
        JiraSettings settings = settingsService.getOrCreate();
        Map<Long, Contact> contactsById = contactRepository.findByActiveTrue().stream()
            .collect(Collectors.toMap(Contact::getId, c -> c, (a, b) -> a));

        List<ActionItemDto> items = new ArrayList<>();
        for (JiraIssue issue : issueRepository.findOpenWithAssigneeContact()) {
            Contact assignee = contactsById.get(issue.getAssigneeContactId());
            if (!syncService.isTeamFollowUp(settings, issue, assignee)) continue;

            ActionItemDto item = new ActionItemDto();
            item.setType("JIRA");
            item.setId(issue.getId());
            item.setTitle("[" + issue.getIssueKey() + "] " + nullToEmpty(issue.getSummary()));
            item.setSubtitle(buildSubtitle(assignee, issue, settings));
            item.setUrgency(resolveUrgency(issue, settings));
            item.setStatus(issue.getStatus());
            item.setRoute("/jira/issues");
            item.setTimestamp(issue.getJiraUpdatedAt());
            items.add(item);
            if (items.size() >= 30) break;
        }
        return items;
    }

    private String buildSubtitle(Contact assignee, JiraIssue issue, JiraSettings settings) {
        String name = assignee != null && assignee.getName() != null
            ? assignee.getName()
            : nullToEmpty(issue.getAssigneeDisplayName());
        List<String> parts = new ArrayList<>();
        if (syncService.isDueTodayOrOverdue(issue)) {
            parts.add(issue.getDueDate() != null && issue.getDueDate().isBefore(LocalDate.now())
                ? "overdue" : "due today");
        }
        if (syncService.isStale(settings, issue)) {
            LocalDate ref = (issue.getLastCommentAt() != null ? issue.getLastCommentAt() : issue.getJiraUpdatedAt()).toLocalDate();
            long days = ChronoUnit.DAYS.between(ref, LocalDate.now());
            parts.add("stale " + days + " days");
        }
        String detail = parts.isEmpty() ? issue.getStatus() : String.join(", ", parts);
        return name + " — " + detail;
    }

    private String resolveUrgency(JiraIssue issue, JiraSettings settings) {
        if (syncService.isDueTodayOrOverdue(issue)) return "HIGH";
        if (syncService.isStale(settings, issue)) return "MEDIUM";
        return "LOW";
    }

    private static String firstNonBlank(String primary, String fallback) {
        if (primary != null && !primary.isBlank()) return primary;
        return fallback;
    }

    private static String nullToEmpty(String s) {
        return s == null ? "" : s;
    }
}
