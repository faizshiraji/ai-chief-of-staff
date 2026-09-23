package com.stardust.assistant.connector.jira;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

@Service
@RequiredArgsConstructor
@Slf4j
public class JiraWeeklyStatsService {

    private static final DateTimeFormatter DAY_LABEL = DateTimeFormatter.ofPattern("EEE d MMM");
    private static final int MAX_FETCH = 5000;
    private static final int TOP_PERSONS = 20;
    private static final String UNASSIGNED = "(Unassigned)";

    private final JiraSettingsService settingsService;
    private final JiraApiClient apiClient;
    private final JiraIssueRepository issueRepository;

    public JiraWeeklyStatsResponse build(LocalDate from, LocalDate to, String project) {
        JiraSettings settings = settingsService.getActiveSettings();
        if (settings == null) {
            throw new IllegalStateException("Jira is not configured or disabled");
        }

        LocalDate rangeTo = to != null ? to : LocalDate.now();
        LocalDate rangeFrom = from != null ? from : rangeTo.minusDays(6);
        if (rangeFrom.isAfter(rangeTo)) {
            LocalDate tmp = rangeFrom;
            rangeFrom = rangeTo;
            rangeTo = tmp;
        }

        long days = ChronoUnit.DAYS.between(rangeFrom, rangeTo) + 1;
        LocalDate priorTo = rangeFrom.minusDays(1);
        LocalDate priorFrom = priorTo.minusDays(days - 1);

        String projectKey = blankToNull(project);
        int staleDays = settings.getStaleDays() > 0 ? settings.getStaleDays() : 3;
        LocalDateTime staleCutoff = LocalDate.now().minusDays(staleDays).atStartOfDay();

        List<JiraApiClient.ResolvedIssue> resolved = fetchResolved(settings, projectKey, rangeFrom, rangeTo);
        List<JiraApiClient.ResolvedIssue> priorResolved = fetchResolved(settings, projectKey, priorFrom, priorTo);
        List<JiraIssue> openIssues = issueRepository.findOpenIssues(projectKey);

        Map<String, Long> daily = new TreeMap<>();
        Map<String, Long> doneByProject = new LinkedHashMap<>();
        Map<String, Long> doneByPerson = new LinkedHashMap<>();
        Map<String, String> personNames = new LinkedHashMap<>();

        for (JiraApiClient.ResolvedIssue issue : resolved) {
            if (issue.resolvedAt() == null) continue;
            if (issue.resolvedAt().isBefore(rangeFrom) || issue.resolvedAt().isAfter(rangeTo)) continue;
            daily.merge(issue.resolvedAt().toString(), 1L, Long::sum);
            String proj = issue.projectKey() != null ? issue.projectKey() : "?";
            doneByProject.merge(proj, 1L, Long::sum);
            String name = normalizeAssignee(issue.assigneeDisplayName());
            String key = name.toLowerCase(Locale.ROOT);
            personNames.putIfAbsent(key, name);
            doneByPerson.merge(key, 1L, Long::sum);
        }
        fillDaily(daily, rangeFrom, rangeTo);

        Map<String, long[]> openByProject = new LinkedHashMap<>(); // open, stale, overdue
        Map<String, long[]> openByPerson = new LinkedHashMap<>();
        long openNow = 0;
        long staleOpen = 0;
        long overdueOpen = 0;
        long unassignedOpen = 0;
        List<JiraWeeklyStatsResponse.IssueRow> staleList = new ArrayList<>();
        List<JiraWeeklyStatsResponse.IssueRow> overdueList = new ArrayList<>();

        for (JiraIssue issue : openIssues) {
            openNow++;
            boolean stale = isStale(issue, staleCutoff);
            boolean overdue = isOverdue(issue);
            boolean unassigned = isUnassigned(issue);
            if (stale) staleOpen++;
            if (overdue) overdueOpen++;
            if (unassigned) unassignedOpen++;

            String proj = issue.getProjectKey() != null ? issue.getProjectKey() : "?";
            long[] pStats = openByProject.computeIfAbsent(proj, k -> new long[3]);
            pStats[0]++;
            if (stale) pStats[1]++;
            if (overdue) pStats[2]++;

            String name = normalizeAssignee(issue.getAssigneeDisplayName());
            String key = name.toLowerCase(Locale.ROOT);
            personNames.putIfAbsent(key, name);
            long[] uStats = openByPerson.computeIfAbsent(key, k -> new long[3]);
            uStats[0]++;
            if (stale) uStats[1]++;
            if (overdue) uStats[2]++;

            if (stale) staleList.add(toIssueRow(issue, staleDays(issue)));
            if (overdue) overdueList.add(toIssueRow(issue, staleDays(issue)));
        }

        staleList.sort(Comparator.comparingLong(JiraWeeklyStatsResponse.IssueRow::getDaysStale).reversed());
        overdueList.sort(Comparator
            .comparing((JiraWeeklyStatsResponse.IssueRow r) -> r.getDueDate() == null ? "9999" : r.getDueDate())
            .thenComparing(JiraWeeklyStatsResponse.IssueRow::getIssueKey));
        if (staleList.size() > 10) staleList = new ArrayList<>(staleList.subList(0, 10));
        if (overdueList.size() > 10) overdueList = new ArrayList<>(overdueList.subList(0, 10));

        Set<String> projectKeys = new LinkedHashSet<>();
        projectKeys.addAll(doneByProject.keySet());
        projectKeys.addAll(openByProject.keySet());
        for (String k : configuredProjects(settings)) {
            if (projectKey == null || projectKey.equalsIgnoreCase(k)) projectKeys.add(k);
        }

        List<JiraWeeklyStatsResponse.ProjectRow> projects = new ArrayList<>();
        for (String pk : projectKeys) {
            JiraWeeklyStatsResponse.ProjectRow row = new JiraWeeklyStatsResponse.ProjectRow();
            row.setProjectKey(pk);
            row.setLabel(projectLabel(pk));
            row.setDone(doneByProject.getOrDefault(pk, 0L));
            long[] o = openByProject.getOrDefault(pk, new long[3]);
            row.setOpen(o[0]);
            row.setStale(o[1]);
            row.setOverdue(o[2]);
            projects.add(row);
        }
        projects.sort(Comparator.comparingLong((JiraWeeklyStatsResponse.ProjectRow r) -> r.getOpen() + r.getDone()).reversed());

        List<JiraWeeklyStatsResponse.PersonRow> persons = new ArrayList<>();
        for (String key : personNames.keySet()) {
            long done = doneByPerson.getOrDefault(key, 0L);
            long[] o = openByPerson.getOrDefault(key, new long[3]);
            if (done == 0 && o[0] == 0) continue;
            JiraWeeklyStatsResponse.PersonRow row = new JiraWeeklyStatsResponse.PersonRow();
            row.setName(personNames.get(key));
            row.setDone(done);
            row.setOpen(o[0]);
            row.setStale(o[1]);
            row.setOverdue(o[2]);
            row.setTotal(done + o[0]);
            persons.add(row);
        }
        persons.sort(Comparator.comparingLong(JiraWeeklyStatsResponse.PersonRow::getOpen).reversed()
            .thenComparing(Comparator.comparingLong(JiraWeeklyStatsResponse.PersonRow::getTotal).reversed())
            .thenComparing(JiraWeeklyStatsResponse.PersonRow::getName));

        List<JiraWeeklyStatsResponse.Contributor> top = persons.stream()
            .filter(p -> p.getDone() > 0)
            .sorted(Comparator.comparingLong(JiraWeeklyStatsResponse.PersonRow::getDone).reversed())
            .limit(5)
            .map(p -> {
                JiraWeeklyStatsResponse.Contributor c = new JiraWeeklyStatsResponse.Contributor();
                c.setName(p.getName());
                c.setDone(p.getDone());
                return c;
            })
            .toList();

        if (persons.size() > TOP_PERSONS) {
            List<JiraWeeklyStatsResponse.PersonRow> topP = new ArrayList<>(persons.subList(0, TOP_PERSONS));
            long od = 0, oo = 0, os = 0, ov = 0;
            for (int i = TOP_PERSONS; i < persons.size(); i++) {
                JiraWeeklyStatsResponse.PersonRow p = persons.get(i);
                od += p.getDone();
                oo += p.getOpen();
                os += p.getStale();
                ov += p.getOverdue();
            }
            JiraWeeklyStatsResponse.PersonRow others = new JiraWeeklyStatsResponse.PersonRow();
            others.setName("Others");
            others.setDone(od);
            others.setOpen(oo);
            others.setStale(os);
            others.setOverdue(ov);
            others.setTotal(od + oo);
            topP.add(others);
            persons = topP;
        }

        List<JiraWeeklyStatsResponse.DayBucket> dailyBuckets = new ArrayList<>();
        for (Map.Entry<String, Long> e : daily.entrySet()) {
            LocalDate d = LocalDate.parse(e.getKey());
            dailyBuckets.add(new JiraWeeklyStatsResponse.DayBucket(e.getKey(), d.format(DAY_LABEL), e.getValue()));
        }

        long doneThisWeek = resolved.size();
        long donePrior = priorResolved.size();
        // openPriorApprox: not historically stored — report 0 delta meaning "n/a"; use openNow as snapshot only
        long openDelta = 0;

        JiraWeeklyStatsResponse response = new JiraWeeklyStatsResponse();
        response.setFrom(rangeFrom.toString());
        response.setTo(rangeTo.toString());
        response.setPriorFrom(priorFrom.toString());
        response.setPriorTo(priorTo.toString());
        response.setProject(projectKey != null ? projectKey : "all");
        response.setStaleDays(staleDays);
        response.setDoneThisWeek(doneThisWeek);
        response.setDonePriorWeek(donePrior);
        response.setDoneDelta(doneThisWeek - donePrior);
        response.setOpenNow(openNow);
        response.setOpenPriorApprox(0);
        response.setOpenDelta(openDelta);
        response.setStaleOpen(staleOpen);
        response.setOverdueOpen(overdueOpen);
        response.setUnassignedOpen(unassignedOpen);
        response.setTruncated(resolved.size() >= MAX_FETCH || priorResolved.size() >= MAX_FETCH);
        response.setDaily(dailyBuckets);
        response.setByProject(projects);
        response.setByPerson(persons);
        response.setStaleIssues(staleList);
        response.setOverdueIssues(overdueList);
        response.setTopContributors(top);
        response.setProjectLabels(Map.of(
            "DO", "DO · MiME Connect",
            "CCL", "CCL",
            "CCDL", "CCDL",
            "KTBL", "KTBL"
        ));
        response.setNarrative(buildNarrative(response));
        return response;
    }

    private List<JiraApiClient.ResolvedIssue> fetchResolved(
        JiraSettings settings, String projectKey, LocalDate from, LocalDate to
    ) {
        String jql = buildDoneJql(settings, projectKey, from, to);
        try {
            return apiClient.searchResolvedIssues(settings, jql, MAX_FETCH);
        } catch (Exception e) {
            log.error("Weekly resolved fetch failed: {}", e.getMessage());
            throw new IllegalStateException("Failed to load weekly stats: " + e.getMessage(), e);
        }
    }

    private String buildNarrative(JiraWeeklyStatsResponse r) {
        StringBuilder sb = new StringBuilder();
        sb.append("Weekly Jira team report (").append(r.getFrom()).append(" → ").append(r.getTo()).append(")\n");
        sb.append("Project filter: ").append(projectLabel(r.getProject())).append("\n\n");

        sb.append("HEADLINE\n");
        sb.append("- Done this period: ").append(r.getDoneThisWeek());
        if (r.getDonePriorWeek() > 0 || r.getDoneDelta() != 0) {
            sb.append(" (prior period ").append(r.getDonePriorWeek())
                .append(", delta ").append(signed(r.getDoneDelta())).append(")");
        }
        sb.append("\n");
        sb.append("- Open now: ").append(r.getOpenNow())
            .append(" | Stale (≥").append(r.getStaleDays()).append("d): ").append(r.getStaleOpen())
            .append(" | Overdue: ").append(r.getOverdueOpen())
            .append(" | Unassigned: ").append(r.getUnassignedOpen()).append("\n\n");

        sb.append("BY PROJECT\n");
        for (JiraWeeklyStatsResponse.ProjectRow p : r.getByProject()) {
            if (p.getDone() == 0 && p.getOpen() == 0) continue;
            sb.append("- ").append(p.getLabel())
                .append(": done ").append(p.getDone())
                .append(", open ").append(p.getOpen())
                .append(", stale ").append(p.getStale())
                .append(", overdue ").append(p.getOverdue()).append("\n");
        }
        sb.append("\n");

        sb.append("TOP CONTRIBUTORS (done)\n");
        if (r.getTopContributors().isEmpty()) {
            sb.append("- None in this range\n");
        } else {
            for (JiraWeeklyStatsResponse.Contributor c : r.getTopContributors()) {
                sb.append("- ").append(c.getName()).append(": ").append(c.getDone()).append("\n");
            }
        }
        sb.append("\n");

        sb.append("WATCH — highest open load\n");
        r.getByPerson().stream().filter(p -> p.getOpen() > 0).limit(5).forEach(p ->
            sb.append("- ").append(p.getName())
                .append(": open ").append(p.getOpen())
                .append(" / done ").append(p.getDone())
                .append(" (stale ").append(p.getStale())
                .append(", overdue ").append(p.getOverdue()).append(")\n")
        );
        sb.append("\n");

        sb.append("DISCUSS — stale to chase\n");
        if (r.getStaleIssues().isEmpty()) {
            sb.append("- None\n");
        } else {
            for (JiraWeeklyStatsResponse.IssueRow i : r.getStaleIssues()) {
                sb.append("- ").append(i.getIssueKey())
                    .append(" (").append(i.getAssignee()).append(", ")
                    .append(i.getDaysStale()).append("d stale): ")
                    .append(truncate(i.getSummary(), 60)).append("\n");
            }
        }
        sb.append("\n");

        sb.append("DISCUSS — overdue to escalate\n");
        if (r.getOverdueIssues().isEmpty()) {
            sb.append("- None\n");
        } else {
            for (JiraWeeklyStatsResponse.IssueRow i : r.getOverdueIssues()) {
                sb.append("- ").append(i.getIssueKey())
                    .append(" (").append(i.getAssignee())
                    .append(", due ").append(i.getDueDate() != null ? i.getDueDate() : "—")
                    .append("): ").append(truncate(i.getSummary(), 60)).append("\n");
            }
        }
        return sb.toString();
    }

    private String buildDoneJql(JiraSettings settings, String project, LocalDate from, LocalDate to) {
        String projectsClause;
        if (project != null) {
            projectsClause = "project = \"" + project.replace("\"", "") + "\"";
        } else {
            List<String> keys = configuredProjects(settings).stream()
                .map(k -> "\"" + k.replace("\"", "") + "\"")
                .toList();
            projectsClause = keys.isEmpty()
                ? "project is not EMPTY"
                : "project IN (" + String.join(", ", keys) + ")";
        }
        return projectsClause
            + " AND statusCategory = Done"
            + " AND resolved >= \"" + from + "\""
            + " AND resolved <= \"" + to + "\""
            + " ORDER BY resolved ASC";
    }

    private List<String> configuredProjects(JiraSettings settings) {
        return Arrays.stream(nullToEmpty(settings.getProjectKeys()).split(","))
            .map(String::trim)
            .filter(s -> !s.isEmpty())
            .toList();
    }

    private static void fillDaily(Map<String, Long> daily, LocalDate from, LocalDate to) {
        LocalDate cursor = from;
        while (!cursor.isAfter(to)) {
            daily.putIfAbsent(cursor.toString(), 0L);
            cursor = cursor.plusDays(1);
        }
    }

    private static boolean isStale(JiraIssue issue, LocalDateTime cutoff) {
        LocalDateTime ref = issue.getLastCommentAt() != null ? issue.getLastCommentAt() : issue.getJiraUpdatedAt();
        return ref != null && ref.isBefore(cutoff);
    }

    private static boolean isOverdue(JiraIssue issue) {
        return issue.getDueDate() != null && issue.getDueDate().isBefore(LocalDate.now());
    }

    private static boolean isUnassigned(JiraIssue issue) {
        return (issue.getAssigneeDisplayName() == null || issue.getAssigneeDisplayName().isBlank())
            && (issue.getAssigneeEmail() == null || issue.getAssigneeEmail().isBlank());
    }

    private static long staleDays(JiraIssue issue) {
        LocalDateTime ref = issue.getLastCommentAt() != null ? issue.getLastCommentAt() : issue.getJiraUpdatedAt();
        if (ref == null) return 0;
        return Math.max(0, ChronoUnit.DAYS.between(ref.toLocalDate(), LocalDate.now()));
    }

    private static JiraWeeklyStatsResponse.IssueRow toIssueRow(JiraIssue issue, long daysStale) {
        JiraWeeklyStatsResponse.IssueRow row = new JiraWeeklyStatsResponse.IssueRow();
        row.setIssueKey(issue.getIssueKey());
        row.setSummary(issue.getSummary());
        row.setProjectKey(issue.getProjectKey());
        row.setAssignee(normalizeAssignee(issue.getAssigneeDisplayName()));
        row.setStatus(issue.getStatus());
        row.setDaysStale(daysStale);
        row.setDueDate(issue.getDueDate() != null ? issue.getDueDate().toString() : null);
        row.setJiraUrl(issue.getJiraUrl());
        return row;
    }

    private static String normalizeAssignee(String name) {
        if (name == null || name.isBlank()) return UNASSIGNED;
        return name.trim();
    }

    private static String projectLabel(String key) {
        if (key == null || "all".equalsIgnoreCase(key)) return "All active";
        if ("DO".equalsIgnoreCase(key)) return "DO · MiME Connect";
        return key;
    }

    private static String signed(long n) {
        return n > 0 ? "+" + n : Long.toString(n);
    }

    private static String truncate(String s, int max) {
        if (s == null) return "";
        return s.length() <= max ? s : s.substring(0, max) + "…";
    }

    private static String blankToNull(String value) {
        if (value == null || value.isBlank() || "all".equalsIgnoreCase(value)) return null;
        return value.trim();
    }

    private static String nullToEmpty(String s) {
        return s == null ? "" : s;
    }
}
