package com.stardust.assistant.register;

import com.stardust.assistant.connector.jira.JiraIssue;
import com.stardust.assistant.connector.jira.JiraIssueRepository;
import com.stardust.assistant.task.Task;
import com.stardust.assistant.task.TaskRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ProjectPacketQuery {

    private final ConvDigestRepository convDigestRepository;
    private final ProjectRepository projectRepository;
    private final TaskRepository taskRepository;
    private final JiraIssueRepository jiraIssueRepository;

    public record ProjectPacket(
        String projectHint,
        LocalDate startAt,
        LocalDate lastUpdateAt,
        int convCount,
        int msgCount,
        String topPeople,
        int openTasks,
        String maxUrgency,
        int jiraOpen,
        int jiraTotal,
        LocalDate jiraNextDue
    ) {}

    public List<ProjectPacket> buildPackets() {
        List<ConvDigest> labeled = convDigestRepository.findByProjectHintIsNotNullOrderByLastAtDesc();
        Map<String, List<ConvDigest>> byHint = new LinkedHashMap<>();
        for (ConvDigest d : labeled) {
            if (d.getProjectHint() == null || d.getProjectHint().isBlank()) continue;
            if ("UNKNOWN".equalsIgnoreCase(d.getProjectHint())) continue;
            byHint.computeIfAbsent(d.getProjectHint(), k -> new ArrayList<>()).add(d);
        }

        List<Task> openTasks = taskRepository.findByStatusInOrderByCreatedAtDesc(
            List.of("PENDING", "APPROVED", "IN_PROGRESS"));
        Map<String, List<Task>> tasksByHint = new HashMap<>();
        // Tasks aren't linked to project_hint directly; attribute via digest people/time loosely —
        // better: skip message join when no message linkage to digests. Spec says join tasks on
        // message_record_id + message_source — digests don't store those. Use open tasks whose
        // title/summary contains the project hint as a pragmatic match, plus count 0 otherwise.
        for (Task t : openTasks) {
            String blob = ((t.getTitle() != null ? t.getTitle() : "") + " "
                + (t.getSummary() != null ? t.getSummary() : "")).toLowerCase(Locale.ROOT);
            for (String hint : byHint.keySet()) {
                if (blob.contains(hint.toLowerCase(Locale.ROOT))) {
                    tasksByHint.computeIfAbsent(hint, k -> new ArrayList<>()).add(t);
                }
            }
        }

        List<ProjectPacket> packets = new ArrayList<>();
        for (Map.Entry<String, List<ConvDigest>> e : byHint.entrySet()) {
            String hint = e.getKey();
            List<ConvDigest> digests = e.getValue();
            LocalDate start = digests.stream()
                .map(ConvDigest::getFirstAt)
                .filter(Objects::nonNull)
                .min(Comparator.naturalOrder())
                .map(java.time.LocalDateTime::toLocalDate)
                .orElse(null);
            LocalDate last = digests.stream()
                .map(ConvDigest::getLastAt)
                .filter(Objects::nonNull)
                .max(Comparator.naturalOrder())
                .map(java.time.LocalDateTime::toLocalDate)
                .orElse(null);
            int msgCount = digests.stream().mapToInt(ConvDigest::getMsgCount).sum();
            String topPeople = digests.stream()
                .map(ConvDigest::getPeople)
                .filter(Objects::nonNull)
                .flatMap(p -> java.util.Arrays.stream(p.split(",")))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .collect(Collectors.groupingBy(s -> s, Collectors.counting()))
                .entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed())
                .limit(5)
                .map(Map.Entry::getKey)
                .collect(Collectors.joining(", "));

            List<Task> hintTasks = tasksByHint.getOrDefault(hint, List.of());
            String maxUrgency = hintTasks.stream()
                .map(Task::getUrgency)
                .filter(Objects::nonNull)
                .max(Comparator.comparingInt(ProjectPacketQuery::urgencyRank))
                .orElse(null);

            String jiraKey = guessJiraKey(hint);
            List<JiraIssue> jira = jiraKey != null
                ? jiraIssueRepository.findOpenIssues(jiraKey)
                : List.of();
            int jiraOpen = jira.size();
            int jiraTotal = jiraKey != null
                ? (int) jiraIssueRepository.findAll().stream()
                    .filter(j -> jiraKey.equalsIgnoreCase(j.getProjectKey())).count()
                : 0;
            LocalDate nextDue = jira.stream()
                .map(JiraIssue::getDueDate)
                .filter(Objects::nonNull)
                .min(Comparator.naturalOrder())
                .orElse(null);

            packets.add(new ProjectPacket(
                hint, start, last, digests.size(), msgCount, topPeople,
                hintTasks.size(), maxUrgency, jiraOpen, jiraTotal, nextDue
            ));
        }
        return packets;
    }

    /** Mechanical upsert of start/last dates onto projects rows (no LLM). */
    public int applyMechanicalDates() {
        int updated = 0;
        for (ProjectPacket packet : buildPackets()) {
            Project project = projectRepository.findByNameIgnoreCase(packet.projectHint())
                .orElseGet(() -> {
                    Project p = new Project();
                    p.setName(truncate(packet.projectHint(), 160));
                    p.setStatus("active");
                    p.setUncertain(false);
                    return p;
                });
            if (project.getStartAt() == null || (packet.startAt() != null && packet.startAt().isBefore(project.getStartAt()))) {
                project.setStartAt(packet.startAt());
            }
            if (project.getLastUpdateAt() == null
                || (packet.lastUpdateAt() != null && packet.lastUpdateAt().isAfter(project.getLastUpdateAt()))) {
                project.setLastUpdateAt(packet.lastUpdateAt());
            }
            if (project.getJiraProjectKey() == null) {
                project.setJiraProjectKey(guessJiraKey(packet.projectHint()));
            }
            projectRepository.save(project);
            updated++;
        }
        return updated;
    }

    private static String guessJiraKey(String hint) {
        if (hint == null) return null;
        String upper = hint.trim().toUpperCase(Locale.ROOT);
        if (upper.matches("[A-Z]{2,10}")) return upper;
        if (upper.contains("MIME") || upper.contains("CONNECT") || upper.equals("DO")) return "DO";
        if (upper.contains("CCL") || upper.contains("CCPLC")) return "CCL";
        if (upper.contains("KTBL")) return "KTBL";
        if (upper.contains("CCDL")) return "CCDL";
        return null;
    }

    private static int urgencyRank(String urgency) {
        if (urgency == null) return 0;
        return switch (urgency.toUpperCase(Locale.ROOT)) {
            case "HIGH" -> 3;
            case "MEDIUM" -> 2;
            case "LOW" -> 1;
            default -> 0;
        };
    }

    private static String truncate(String s, int max) {
        if (s == null) return null;
        return s.length() <= max ? s : s.substring(0, max);
    }
}
