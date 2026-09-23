package com.stardust.assistant.connector.jira;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class JiraDoneStatsService {

    private static final DateTimeFormatter DAY_LABEL = DateTimeFormatter.ofPattern("d MMM");
    private static final DateTimeFormatter MONTH_LABEL = DateTimeFormatter.ofPattern("MMM yyyy");
    private static final int MAX_FETCH = 5000;
    private static final int TOP_USERS = 20;
    private static final String UNASSIGNED = "(Unassigned)";

    private final JiraSettingsService settingsService;
    private final JiraApiClient apiClient;
    private final JiraIssueRepository issueRepository;

    public JiraDoneStatsResponse build(
        String groupBy,
        LocalDate from,
        LocalDate to,
        String project
    ) {
        JiraSettings settings = settingsService.getActiveSettings();
        if (settings == null) {
            throw new IllegalStateException("Jira is not configured or disabled");
        }

        String period = normalizeGroupBy(groupBy);
        LocalDate rangeTo = to != null ? to : LocalDate.now();
        LocalDate rangeFrom = from != null ? from : defaultFrom(period, rangeTo);
        if (rangeFrom.isAfter(rangeTo)) {
            LocalDate tmp = rangeFrom;
            rangeFrom = rangeTo;
            rangeTo = tmp;
        }

        String projectKey = blankToNull(project);
        String jql = buildDoneJql(settings, projectKey, rangeFrom, rangeTo);
        List<JiraApiClient.ResolvedIssue> resolved;
        try {
            resolved = apiClient.searchResolvedIssues(settings, jql, MAX_FETCH);
        } catch (Exception e) {
            log.error("Jira done stats failed: {}", e.getMessage());
            throw new IllegalStateException("Failed to load done stats: " + e.getMessage(), e);
        }

        Map<String, Long> buckets = new TreeMap<>();
        Map<String, Long> byProject = new LinkedHashMap<>();
        Map<String, Long> doneByUser = new LinkedHashMap<>();
        Map<String, String> displayNames = new LinkedHashMap<>();

        for (JiraApiClient.ResolvedIssue issue : resolved) {
            if (issue.resolvedAt() == null) continue;
            if (issue.resolvedAt().isBefore(rangeFrom) || issue.resolvedAt().isAfter(rangeTo)) continue;
            String key = bucketKey(period, issue.resolvedAt());
            buckets.merge(key, 1L, Long::sum);
            String proj = issue.projectKey() != null ? issue.projectKey() : "?";
            byProject.merge(proj, 1L, Long::sum);

            String name = normalizeAssignee(issue.assigneeDisplayName());
            String normKey = name.toLowerCase(Locale.ROOT);
            displayNames.putIfAbsent(normKey, name);
            doneByUser.merge(normKey, 1L, Long::sum);
        }

        fillEmptyBuckets(buckets, period, rangeFrom, rangeTo);

        Map<String, Long> openByUser = new LinkedHashMap<>();
        for (Object[] row : issueRepository.countOpenByAssignee(projectKey)) {
            String name = normalizeAssignee(row[0] != null ? row[0].toString() : null);
            long count = row[1] instanceof Number n ? n.longValue() : 0L;
            String normKey = name.toLowerCase(Locale.ROOT);
            displayNames.putIfAbsent(normKey, name);
            openByUser.merge(normKey, count, Long::sum);
        }

        JiraDoneStatsResponse response = new JiraDoneStatsResponse();
        response.setGroupBy(period);
        response.setFrom(rangeFrom.toString());
        response.setTo(rangeTo.toString());
        response.setProject(projectKey != null ? projectKey : "all");
        response.setTotalDone(resolved.size());
        response.setTruncated(resolved.size() >= MAX_FETCH);
        response.setByProject(byProject.entrySet().stream()
            .sorted((a, b) -> Long.compare(b.getValue(), a.getValue()))
            .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue, (a, b) -> a, LinkedHashMap::new)));

        List<JiraDoneStatsResponse.Bucket> list = new ArrayList<>();
        for (Map.Entry<String, Long> e : buckets.entrySet()) {
            list.add(new JiraDoneStatsResponse.Bucket(e.getKey(), bucketLabel(period, e.getKey()), e.getValue()));
        }
        response.setBuckets(list);
        response.setByUser(buildUserSlices(displayNames, doneByUser, openByUser));
        return response;
    }

    private List<JiraDoneStatsResponse.UserSlice> buildUserSlices(
        Map<String, String> displayNames,
        Map<String, Long> doneByUser,
        Map<String, Long> openByUser
    ) {
        List<JiraDoneStatsResponse.UserSlice> all = new ArrayList<>();
        for (String key : displayNames.keySet()) {
            long done = doneByUser.getOrDefault(key, 0L);
            long open = openByUser.getOrDefault(key, 0L);
            if (done == 0 && open == 0) continue;
            all.add(new JiraDoneStatsResponse.UserSlice(displayNames.get(key), done, open));
        }
        all.sort(Comparator.comparingLong(JiraDoneStatsResponse.UserSlice::getTotal).reversed()
            .thenComparing(JiraDoneStatsResponse.UserSlice::getName));

        if (all.size() <= TOP_USERS) return all;

        List<JiraDoneStatsResponse.UserSlice> top = new ArrayList<>(all.subList(0, TOP_USERS));
        long otherDone = 0;
        long otherOpen = 0;
        for (int i = TOP_USERS; i < all.size(); i++) {
            otherDone += all.get(i).getDone();
            otherOpen += all.get(i).getOpen();
        }
        if (otherDone > 0 || otherOpen > 0) {
            top.add(new JiraDoneStatsResponse.UserSlice("Others", otherDone, otherOpen));
        }
        return top;
    }

    private static String normalizeAssignee(String name) {
        if (name == null || name.isBlank()) return UNASSIGNED;
        return name.trim();
    }

    private String buildDoneJql(JiraSettings settings, String project, LocalDate from, LocalDate to) {
        String projectsClause;
        if (project != null) {
            projectsClause = "project = \"" + project.replace("\"", "") + "\"";
        } else {
            List<String> keys = Arrays.stream(nullToEmpty(settings.getProjectKeys()).split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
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

    private static LocalDate defaultFrom(String groupBy, LocalDate to) {
        return switch (groupBy) {
            case "day" -> to.minusDays(29);
            case "week" -> to.minusWeeks(11);
            case "year" -> to.minusYears(4).withDayOfYear(1);
            default -> to.minusMonths(11).withDayOfMonth(1);
        };
    }

    private static String normalizeGroupBy(String groupBy) {
        if (groupBy == null || groupBy.isBlank()) return "month";
        return switch (groupBy.trim().toLowerCase(Locale.ROOT)) {
            case "day", "date" -> "day";
            case "week" -> "week";
            case "year" -> "year";
            default -> "month";
        };
    }

    private static String bucketKey(String groupBy, LocalDate date) {
        return switch (groupBy) {
            case "day" -> date.toString();
            case "week" -> {
                LocalDate monday = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
                yield monday.toString();
            }
            case "year" -> String.valueOf(date.getYear());
            default -> date.getYear() + "-" + String.format("%02d", date.getMonthValue());
        };
    }

    private static String bucketLabel(String groupBy, String key) {
        try {
            return switch (groupBy) {
                case "day" -> LocalDate.parse(key).format(DAY_LABEL);
                case "week" -> {
                    LocalDate start = LocalDate.parse(key);
                    LocalDate end = start.plusDays(6);
                    yield start.format(DAY_LABEL) + "–" + end.format(DAY_LABEL);
                }
                case "year" -> key;
                default -> LocalDate.parse(key + "-01").format(MONTH_LABEL);
            };
        } catch (Exception e) {
            return key;
        }
    }

    private static void fillEmptyBuckets(Map<String, Long> buckets, String groupBy, LocalDate from, LocalDate to) {
        LocalDate cursor = switch (groupBy) {
            case "day" -> from;
            case "week" -> from.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
            case "year" -> from.withDayOfYear(1);
            default -> from.withDayOfMonth(1);
        };
        while (!cursor.isAfter(to)) {
            String key = bucketKey(groupBy, cursor);
            buckets.putIfAbsent(key, 0L);
            cursor = switch (groupBy) {
                case "day" -> cursor.plusDays(1);
                case "week" -> cursor.plusWeeks(1);
                case "year" -> cursor.plusYears(1);
                default -> cursor.plusMonths(1);
            };
        }
    }

    private static String blankToNull(String value) {
        if (value == null || value.isBlank() || "all".equalsIgnoreCase(value)) return null;
        return value.trim();
    }

    private static String nullToEmpty(String s) {
        return s == null ? "" : s;
    }
}
