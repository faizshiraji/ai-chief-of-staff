package com.stardust.assistant.connector.jira;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import okhttp3.*;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

@Component
@RequiredArgsConstructor
@Slf4j
public class JiraApiClient {

    private static final MediaType JSON = MediaType.get("application/json");
    private static final int PAGE_SIZE = 50;
    private static final int MAX_ISSUES = 2000;

    private final OkHttpClient httpClient = new OkHttpClient();
    private final ObjectMapper objectMapper = new ObjectMapper();

    public record JiraUser(String accountId, String email, String displayName) {}

    public record ParsedIssue(
        String issueKey,
        String issueId,
        String projectKey,
        String summary,
        String status,
        String statusCategory,
        String priority,
        String issueType,
        String assigneeAccountId,
        String assigneeEmail,
        String assigneeDisplayName,
        LocalDate dueDate,
        LocalDateTime jiraCreatedAt,
        LocalDateTime jiraUpdatedAt,
        LocalDateTime lastCommentAt,
        String lastCommentPreview,
        String jiraUrl
    ) {}

    public record ResolvedIssue(
        String issueKey,
        String projectKey,
        LocalDate resolvedAt,
        String assigneeDisplayName
    ) {}

    public JiraUser getMyself(JiraSettings settings) throws Exception {
        JsonNode root = getJson(settings, "/rest/api/3/myself");
        return new JiraUser(
            textOrNull(root, "accountId"),
            textOrNull(root, "emailAddress"),
            textOrNull(root, "displayName")
        );
    }

    public List<ParsedIssue> searchOpenIssues(JiraSettings settings, String jql) throws Exception {
        List<ParsedIssue> all = new ArrayList<>();
        String site = settings.normalizedSiteUrl();
        String nextPageToken = null;

        while (all.size() < MAX_ISSUES) {
            ObjectNode body = objectMapper.createObjectNode();
            body.put("jql", jql);
            body.put("maxResults", PAGE_SIZE);
            if (nextPageToken != null && !nextPageToken.isBlank()) {
                body.put("nextPageToken", nextPageToken);
            }
            ArrayNode fields = body.putArray("fields");
            fields.add("summary");
            fields.add("status");
            fields.add("assignee");
            fields.add("updated");
            fields.add("created");
            fields.add("duedate");
            fields.add("priority");
            fields.add("issuetype");
            fields.add("comment");

            // Legacy /rest/api/3/search was removed — use enhanced search/jql
            JsonNode root = postJson(settings, "/rest/api/3/search/jql", body.toString());
            JsonNode issues = root.path("issues");
            if (!issues.isArray() || issues.isEmpty()) break;

            for (JsonNode issue : issues) {
                all.add(parseIssue(issue, site));
                if (all.size() >= MAX_ISSUES) break;
            }

            nextPageToken = textOrNull(root, "nextPageToken");
            boolean isLast = root.path("isLast").asBoolean(nextPageToken == null);
            if (isLast || nextPageToken == null || nextPageToken.isBlank()) break;
        }

        return all;
    }

    /**
     * Fetch Done issues with resolution dates for throughput charts.
     * Only pulls key + resolutiondate (+ assignee/project) to stay light.
     */
    public List<ResolvedIssue> searchResolvedIssues(JiraSettings settings, String jql, int maxIssues) throws Exception {
        List<ResolvedIssue> all = new ArrayList<>();
        String nextPageToken = null;
        int limit = Math.max(50, Math.min(maxIssues, 5000));

        while (all.size() < limit) {
            ObjectNode body = objectMapper.createObjectNode();
            body.put("jql", jql);
            body.put("maxResults", PAGE_SIZE);
            if (nextPageToken != null && !nextPageToken.isBlank()) {
                body.put("nextPageToken", nextPageToken);
            }
            ArrayNode fields = body.putArray("fields");
            fields.add("resolutiondate");
            fields.add("assignee");
            fields.add("project");

            JsonNode root = postJson(settings, "/rest/api/3/search/jql", body.toString());
            JsonNode issues = root.path("issues");
            if (!issues.isArray() || issues.isEmpty()) break;

            for (JsonNode issue : issues) {
                String key = textOrNull(issue, "key");
                JsonNode fieldsNode = issue.path("fields");
                LocalDate resolved = parseDate(textOrNull(fieldsNode, "resolutiondate"));
                if (resolved == null) continue;

                String projectKey = textOrNull(fieldsNode.path("project"), "key");
                if (projectKey == null && key != null && key.contains("-")) {
                    projectKey = key.substring(0, key.indexOf('-'));
                }
                String assigneeName = null;
                JsonNode assignee = fieldsNode.path("assignee");
                if (!assignee.isMissingNode() && !assignee.isNull()) {
                    assigneeName = textOrNull(assignee, "displayName");
                }

                all.add(new ResolvedIssue(key, projectKey, resolved, assigneeName));
                if (all.size() >= limit) break;
            }

            nextPageToken = textOrNull(root, "nextPageToken");
            boolean isLast = root.path("isLast").asBoolean(nextPageToken == null);
            if (isLast || nextPageToken == null || nextPageToken.isBlank()) break;
        }

        return all;
    }

    private ParsedIssue parseIssue(JsonNode issue, String siteUrl) {
        String key = textOrNull(issue, "key");
        String id = textOrNull(issue, "id");
        JsonNode fields = issue.path("fields");

        JsonNode status = fields.path("status");
        String statusName = textOrNull(status, "name");
        String statusCategory = textOrNull(status.path("statusCategory"), "name");

        JsonNode assignee = fields.path("assignee");
        String assigneeAccountId = null;
        String assigneeEmail = null;
        String assigneeDisplayName = null;
        if (!assignee.isMissingNode() && !assignee.isNull()) {
            assigneeAccountId = textOrNull(assignee, "accountId");
            assigneeEmail = textOrNull(assignee, "emailAddress");
            assigneeDisplayName = textOrNull(assignee, "displayName");
        }

        JsonNode commentBlock = fields.path("comment");
        LocalDateTime lastCommentAt = null;
        String lastCommentPreview = null;
        if (commentBlock.isObject()) {
            JsonNode comments = commentBlock.path("comments");
            if (comments.isArray() && !comments.isEmpty()) {
                JsonNode last = comments.get(comments.size() - 1);
                lastCommentAt = parseDateTime(textOrNull(last, "created"));
                JsonNode body = last.path("body");
                lastCommentPreview = extractCommentText(body);
            }
        }

        String projectKey = key != null && key.contains("-") ? key.substring(0, key.indexOf('-')) : null;

        return new ParsedIssue(
            key,
            id,
            projectKey,
            textOrNull(fields, "summary"),
            statusName,
            statusCategory,
            textOrNull(fields.path("priority"), "name"),
            textOrNull(fields.path("issuetype"), "name"),
            assigneeAccountId,
            assigneeEmail,
            assigneeDisplayName,
            parseDate(textOrNull(fields, "duedate")),
            parseDateTime(textOrNull(fields, "created")),
            parseDateTime(textOrNull(fields, "updated")),
            lastCommentAt,
            lastCommentPreview,
            siteUrl + "/browse/" + key
        );
    }

    private String extractCommentText(JsonNode body) {
        if (body == null || body.isMissingNode() || body.isNull()) return null;
        if (body.isTextual()) return truncate(body.asText(), 200);
        StringBuilder sb = new StringBuilder();
        collectText(body, sb);
        String text = sb.toString().trim();
        return text.isEmpty() ? null : truncate(text, 200);
    }

    private void collectText(JsonNode node, StringBuilder sb) {
        if (node == null || node.isMissingNode() || node.isNull()) return;
        if (node.isTextual()) {
            if (!sb.isEmpty()) sb.append(' ');
            sb.append(node.asText());
            return;
        }
        if (node.has("text")) {
            if (!sb.isEmpty()) sb.append(' ');
            sb.append(node.get("text").asText());
        }
        if (node.has("content") && node.get("content").isArray()) {
            for (JsonNode child : node.get("content")) {
                collectText(child, sb);
            }
        }
    }

    private JsonNode getJson(JiraSettings settings, String path) throws Exception {
        Request request = new Request.Builder()
            .url(settings.normalizedSiteUrl() + path)
            .addHeader("Authorization", basicAuth(settings))
            .addHeader("Accept", "application/json")
            .get()
            .build();
        return executeJson(request);
    }

    private JsonNode postJson(JiraSettings settings, String path, String body) throws Exception {
        Request request = new Request.Builder()
            .url(settings.normalizedSiteUrl() + path)
            .addHeader("Authorization", basicAuth(settings))
            .addHeader("Accept", "application/json")
            .addHeader("Content-Type", "application/json")
            .post(RequestBody.create(body, JSON))
            .build();
        return executeJson(request);
    }

    private JsonNode executeJson(Request request) throws Exception {
        try (Response response = httpClient.newCall(request).execute()) {
            String body = response.body() != null ? response.body().string() : "";
            if (!response.isSuccessful()) {
                throw new IllegalStateException("Jira API HTTP " + response.code() + ": "
                    + (body.length() > 300 ? body.substring(0, 300) : body));
            }
            return objectMapper.readTree(body);
        }
    }

    private String basicAuth(JiraSettings settings) {
        String creds = settings.getAccountEmail() + ":" + settings.getApiToken();
        return "Basic " + Base64.getEncoder().encodeToString(creds.getBytes(StandardCharsets.UTF_8));
    }

    private static String textOrNull(JsonNode node, String field) {
        if (node == null || node.isMissingNode() || node.isNull()) return null;
        JsonNode val = node.get(field);
        if (val == null || val.isNull()) return null;
        String text = val.asText();
        return text.isBlank() ? null : text;
    }

    private static LocalDate parseDate(String value) {
        if (value == null || value.isBlank()) return null;
        try {
            return LocalDate.parse(value.substring(0, Math.min(10, value.length())));
        } catch (Exception e) {
            return null;
        }
    }

    private static LocalDateTime parseDateTime(String value) {
        if (value == null || value.isBlank()) return null;
        try {
            // Jira Cloud often returns offsets like +0600 (no colon) which Instant.parse rejects
            String normalized = value.trim();
            if (normalized.matches(".*[+-]\\d{4}$")) {
                normalized = normalized.substring(0, normalized.length() - 2) + ":" + normalized.substring(normalized.length() - 2);
            }
            return LocalDateTime.ofInstant(Instant.parse(normalized), ZoneId.systemDefault());
        } catch (Exception ignored) {
            try {
                return java.time.OffsetDateTime.parse(value).toLocalDateTime();
            } catch (Exception e) {
                return null;
            }
        }
    }

    private static String truncate(String s, int max) {
        if (s == null) return null;
        return s.length() <= max ? s : s.substring(0, max) + "…";
    }
}
