package com.stardust.assistant.connector.jira;

import lombok.RequiredArgsConstructor;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class JiraIssueService {

    private static final Set<String> SORT_FIELDS = Set.of(
        "jiraUpdatedAt", "jiraCreatedAt", "dueDate", "issueKey", "status", "assigneeDisplayName", "priority", "projectKey"
    );
    private static final int EXPORT_MAX_ROWS = 10_000;
    private static final ZoneId DHAKA = ZoneId.of("Asia/Dhaka");
    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter DATETIME_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private static final String[] EXPORT_HEADERS = {
        "Key", "Project", "Summary", "Status", "Assignee", "Priority", "Type", "Due", "Created", "Updated", "URL"
    };

    private final JiraIssueRepository issueRepository;

    public JiraIssuePageResponse list(
        String projectKey,
        String status,
        String assignee,
        String q,
        String dateField,
        LocalDate from,
        LocalDate to,
        boolean excludeDone,
        int page,
        int size,
        String sortBy,
        String sortDir
    ) {
        PageRequest pageable = pageable(sortBy, sortDir, Math.max(page, 0), Math.min(Math.max(size, 1), 100));
        FilterParams filters = resolveFilters(projectKey, status, assignee, q, dateField, from, to, excludeDone);

        Page<JiraIssue> result = issueRepository.searchFiltered(
            filters.projectKey(),
            filters.status(),
            filters.assignee(),
            filters.excludeDone(),
            filters.q(),
            filters.dateField(),
            filters.fromAt(),
            filters.toAt(),
            filters.fromDate(),
            filters.toDate(),
            pageable
        );

        JiraIssuePageResponse response = new JiraIssuePageResponse();
        response.setItems(result.getContent());
        response.setTotalElements(result.getTotalElements());
        response.setTotalPages(result.getTotalPages());
        response.setPage(result.getNumber());
        response.setSize(result.getSize());
        response.setCountsByStatus(toCountMap(issueRepository.countByStatus(excludeDone)));
        response.setCountsByProject(toCountMap(issueRepository.countByProject(excludeDone)));
        return response;
    }

    public byte[] exportXlsx(
        String projectKey,
        String status,
        String assignee,
        String q,
        String dateField,
        LocalDate from,
        LocalDate to,
        boolean excludeDone,
        String sortBy,
        String sortDir
    ) throws Exception {
        PageRequest pageable = pageable(sortBy, sortDir, 0, EXPORT_MAX_ROWS);
        FilterParams filters = resolveFilters(projectKey, status, assignee, q, dateField, from, to, excludeDone);

        List<JiraIssue> issues = issueRepository.searchFiltered(
            filters.projectKey(),
            filters.status(),
            filters.assignee(),
            filters.excludeDone(),
            filters.q(),
            filters.dateField(),
            filters.fromAt(),
            filters.toAt(),
            filters.fromDate(),
            filters.toDate(),
            pageable
        ).getContent();

        try (Workbook workbook = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet("Issues");
            CellStyle headerStyle = workbook.createCellStyle();
            Font headerFont = workbook.createFont();
            headerFont.setBold(true);
            headerStyle.setFont(headerFont);

            Row header = sheet.createRow(0);
            for (int i = 0; i < EXPORT_HEADERS.length; i++) {
                Cell cell = header.createCell(i);
                cell.setCellValue(EXPORT_HEADERS[i]);
                cell.setCellStyle(headerStyle);
            }

            int rowIdx = 1;
            for (JiraIssue issue : issues) {
                Row row = sheet.createRow(rowIdx++);
                row.createCell(0).setCellValue(nullToEmpty(issue.getIssueKey()));
                row.createCell(1).setCellValue(nullToEmpty(issue.getProjectKey()));
                row.createCell(2).setCellValue(nullToEmpty(issue.getSummary()));
                row.createCell(3).setCellValue(nullToEmpty(issue.getStatus()));
                row.createCell(4).setCellValue(
                    issue.getAssigneeDisplayName() != null && !issue.getAssigneeDisplayName().isBlank()
                        ? issue.getAssigneeDisplayName()
                        : "Unassigned"
                );
                row.createCell(5).setCellValue(nullToEmpty(issue.getPriority()));
                row.createCell(6).setCellValue(nullToEmpty(issue.getIssueType()));
                row.createCell(7).setCellValue(formatDate(issue.getDueDate()));
                row.createCell(8).setCellValue(formatDateTime(issue.getJiraCreatedAt()));
                row.createCell(9).setCellValue(formatDateTime(issue.getJiraUpdatedAt()));
                row.createCell(10).setCellValue(nullToEmpty(issue.getJiraUrl()));
            }

            for (int i = 0; i < EXPORT_HEADERS.length; i++) {
                sheet.autoSizeColumn(i);
            }

            workbook.write(out);
            return out.toByteArray();
        }
    }

    public String exportFilename() {
        String day = LocalDate.now(DHAKA).format(DATE_FMT);
        return "jira-issues-" + day + ".xlsx";
    }

    public JiraFilterOptions filterOptions(boolean excludeDone) {
        JiraFilterOptions options = new JiraFilterOptions();
        options.setProjects(issueRepository.findDistinctProjects());
        options.setStatuses(issueRepository.findDistinctStatuses());

        for (Object[] row : issueRepository.countByAssignee(excludeDone)) {
            String name = row[0] != null ? row[0].toString() : "(Unassigned)";
            String email = row[1] != null ? row[1].toString() : "";
            long count = row[2] instanceof Number n ? n.longValue() : 0L;
            String value = email.isBlank()
                ? ("(Unassigned)".equals(name) ? "__unassigned__" : name)
                : email;
            options.getAssignees().add(new JiraFilterOptions.AssigneeOption(
                name,
                value,
                count
            ));
        }
        return options;
    }

    private PageRequest pageable(String sortBy, String sortDir, int page, int size) {
        String sortField = SORT_FIELDS.contains(sortBy) ? sortBy : "jiraUpdatedAt";
        Sort.Direction direction = "asc".equalsIgnoreCase(sortDir) ? Sort.Direction.ASC : Sort.Direction.DESC;
        return PageRequest.of(page, size, Sort.by(direction, sortField));
    }

    private FilterParams resolveFilters(
        String projectKey,
        String status,
        String assignee,
        String q,
        String dateField,
        LocalDate from,
        LocalDate to,
        boolean excludeDone
    ) {
        String normalizedDateField = normalizeDateField(dateField, from, to);
        LocalDateTime fromAt = null;
        LocalDateTime toAt = null;
        LocalDate fromDate = null;
        LocalDate toDate = null;
        if (normalizedDateField != null) {
            if ("due".equals(normalizedDateField)) {
                fromDate = from;
                toDate = to;
            } else {
                fromAt = from != null ? from.atStartOfDay() : null;
                toAt = to != null ? to.atTime(LocalTime.MAX) : null;
            }
        }
        return new FilterParams(
            blankToNull(projectKey),
            blankToNull(status),
            blankToNull(assignee),
            blankToNull(q),
            excludeDone,
            normalizedDateField,
            fromAt,
            toAt,
            fromDate,
            toDate
        );
    }

    private static String normalizeDateField(String dateField, LocalDate from, LocalDate to) {
        if (from == null && to == null) return null;
        if (dateField == null || dateField.isBlank()) return "updated";
        String field = dateField.trim().toLowerCase(Locale.ROOT);
        return switch (field) {
            case "created", "updated", "due" -> field;
            default -> "updated";
        };
    }

    private static Map<String, Long> toCountMap(List<Object[]> rows) {
        Map<String, Long> map = new LinkedHashMap<>();
        for (Object[] row : rows) {
            if (row[0] == null) continue;
            long count = row[1] instanceof Number n ? n.longValue() : 0L;
            map.put(row[0].toString(), count);
        }
        return map;
    }

    private static String blankToNull(String value) {
        if (value == null || value.isBlank() || "all".equalsIgnoreCase(value)) return null;
        return value.trim();
    }

    private static String nullToEmpty(String value) {
        return value != null ? value : "";
    }

    private static String formatDate(LocalDate value) {
        return value != null ? value.format(DATE_FMT) : "";
    }

    private static String formatDateTime(LocalDateTime value) {
        return value != null ? value.format(DATETIME_FMT) : "";
    }

    private record FilterParams(
        String projectKey,
        String status,
        String assignee,
        String q,
        boolean excludeDone,
        String dateField,
        LocalDateTime fromAt,
        LocalDateTime toAt,
        LocalDate fromDate,
        LocalDate toDate
    ) {}
}
