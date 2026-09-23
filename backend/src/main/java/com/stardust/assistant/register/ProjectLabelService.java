package com.stardust.assistant.register;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.stardust.assistant.connector.jira.JiraIssueRepository;
import com.stardust.assistant.settings.claude.ClaudeRuntimeConfig;
import com.stardust.assistant.settings.claude.ClaudeSettingsService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
@Slf4j
public class ProjectLabelService {

    private static final Pattern LINE = Pattern.compile("^(\\d+)\\|([^|]+)\\|(\\d+)\\s*$");
    private static final int BATCH_SIZE = 40;

    private final ConvDigestRepository convDigestRepository;
    private final ProjectRepository projectRepository;
    private final JiraIssueRepository jiraIssueRepository;
    private final ClaudeSettingsService claudeSettingsService;
    private final ObjectMapper objectMapper;
    private final RegisterPromptLoader promptLoader;

    @Value("${claude.api.timeout-seconds:120}")
    private int apiTimeoutSeconds;

    @Transactional
    public int labelUnlabeled() {
        ClaudeRuntimeConfig cfg = claudeSettingsService.getRuntimeConfig();
        if (!cfg.isConfigured()) {
            log.info("ProjectLabel skipped — Claude not configured");
            return 0;
        }

        List<ConvDigest> pending = convDigestRepository.findByLabeledAtIsNullOrderByLastAtDesc();
        if (pending.isEmpty()) return 0;

        Set<String> known = new LinkedHashSet<>();
        projectRepository.findAll().forEach(p -> {
            if (p.getName() != null) known.add(p.getName());
            if (p.getAliases() != null) {
                for (String a : p.getAliases().split("[,;|]")) {
                    if (!a.isBlank()) known.add(a.trim());
                }
            }
        });
        List<String> jiraKeys = jiraIssueRepository.findDistinctProjects();
        String systemPrompt = promptLoader.labelSystemPrompt();

        int labeled = 0;
        OkHttpClient client = httpClient();
        for (int i = 0; i < pending.size(); i += BATCH_SIZE) {
            List<ConvDigest> chunk = pending.subList(i, Math.min(i + BATCH_SIZE, pending.size()));
            try {
                labeled += labelChunk(cfg, client, systemPrompt, known, jiraKeys, chunk);
                for (ConvDigest d : chunk) {
                    if (d.getProjectHint() != null && !d.getProjectHint().isBlank()
                        && !"UNKNOWN".equalsIgnoreCase(d.getProjectHint())) {
                        known.add(d.getProjectHint());
                    }
                }
            } catch (Exception e) {
                log.error("ProjectLabel batch failed: {}", e.getMessage());
            }
        }
        return labeled;
    }

    private int labelChunk(
        ClaudeRuntimeConfig cfg,
        OkHttpClient client,
        String systemPrompt,
        Set<String> known,
        List<String> jiraKeys,
        List<ConvDigest> chunk
    ) throws Exception {
        ObjectNode root = objectMapper.createObjectNode();
        ArrayNode requests = root.putArray("requests");
        for (ConvDigest d : chunk) {
            ObjectNode req = requests.addObject();
            req.put("custom_id", String.valueOf(d.getId()));
            ObjectNode params = req.putObject("params");
            params.put("model", cfg.getHaikuModel());
            params.put("max_tokens", 256);
            ArrayNode system = params.putArray("system");
            ObjectNode sysBlock = system.addObject();
            sysBlock.put("type", "text");
            sysBlock.put("text", systemPrompt + "\nKnown projects: " + String.join(", ", known)
                + "\nJira keys: " + String.join(", ", jiraKeys));
            ObjectNode cache = sysBlock.putObject("cache_control");
            cache.put("type", "ephemeral");
            ArrayNode messages = params.putArray("messages");
            ObjectNode user = messages.addObject();
            user.put("role", "user");
            user.put("content", formatConversation(d));
        }

        String batchesUrl = cfg.getApiUrl().replace("/v1/messages", "/v1/messages/batches");
        if (!batchesUrl.endsWith("/batches")) {
            batchesUrl = "https://api.anthropic.com/v1/messages/batches";
        }

        Request create = new Request.Builder()
            .url(batchesUrl)
            .addHeader("x-api-key", cfg.getApiKey())
            .addHeader("anthropic-version", cfg.getApiVersion())
            .addHeader("anthropic-beta", "message-batches-2024-09-24")
            .addHeader("Content-Type", "application/json")
            .post(RequestBody.create(objectMapper.writeValueAsString(root), MediaType.get("application/json")))
            .build();

        String batchId;
        try (Response response = client.newCall(create).execute()) {
            String body = response.body() != null ? response.body().string() : "";
            if (!response.isSuccessful()) {
                log.warn("Message Batches create HTTP {} — falling back to sync labeling", response.code());
                return labelChunkSync(cfg, client, systemPrompt, known, jiraKeys, chunk);
            }
            batchId = objectMapper.readTree(body).path("id").asText(null);
            if (batchId == null || batchId.isBlank()) {
                return labelChunkSync(cfg, client, systemPrompt, known, jiraKeys, chunk);
            }
        }

        JsonNode batch = pollBatch(client, cfg, batchesUrl, batchId);
        if (batch == null || !"ended".equals(batch.path("processing_status").asText())) {
            log.warn("Batch {} did not end cleanly — sync fallback", batchId);
            return labelChunkSync(cfg, client, systemPrompt, known, jiraKeys, chunk);
        }

        String resultsUrl = batchesUrl + "/" + batchId + "/results";
        Request resultsReq = new Request.Builder()
            .url(resultsUrl)
            .addHeader("x-api-key", cfg.getApiKey())
            .addHeader("anthropic-version", cfg.getApiVersion())
            .addHeader("anthropic-beta", "message-batches-2024-09-24")
            .get()
            .build();

        int labeled = 0;
        try (Response response = client.newCall(resultsReq).execute()) {
            String body = response.body() != null ? response.body().string() : "";
            if (!response.isSuccessful()) {
                return labelChunkSync(cfg, client, systemPrompt, known, jiraKeys, chunk);
            }
            for (String line : body.split("\n")) {
                if (line.isBlank()) continue;
                JsonNode row = objectMapper.readTree(line);
                String customId = row.path("custom_id").asText();
                String text = extractText(row.path("result").path("message"));
                LabelResult parsed = parseLabelLine(text != null ? text : "", customId);
                if (parsed != null) {
                    applyLabel(parsed);
                    labeled++;
                }
            }
        }
        return labeled;
    }

    private int labelChunkSync(
        ClaudeRuntimeConfig cfg,
        OkHttpClient client,
        String systemPrompt,
        Set<String> known,
        List<String> jiraKeys,
        List<ConvDigest> chunk
    ) throws Exception {
        int labeled = 0;
        for (ConvDigest d : chunk) {
            ObjectNode requestMap = objectMapper.createObjectNode();
            requestMap.put("model", cfg.getHaikuModel());
            requestMap.put("max_tokens", 128);
            ArrayNode system = requestMap.putArray("system");
            ObjectNode sysBlock = system.addObject();
            sysBlock.put("type", "text");
            sysBlock.put("text", systemPrompt + "\nKnown projects: " + String.join(", ", known)
                + "\nJira keys: " + String.join(", ", jiraKeys));
            ArrayNode messages = requestMap.putArray("messages");
            ObjectNode user = messages.addObject();
            user.put("role", "user");
            user.put("content", "Reply with one line cid|label|conf for:\n" + formatConversation(d));

            Request request = new Request.Builder()
                .url(cfg.getApiUrl())
                .addHeader("x-api-key", cfg.getApiKey())
                .addHeader("anthropic-version", cfg.getApiVersion())
                .addHeader("Content-Type", "application/json")
                .post(RequestBody.create(objectMapper.writeValueAsString(requestMap), MediaType.get("application/json")))
                .build();
            try (Response response = client.newCall(request).execute()) {
                String body = response.body() != null ? response.body().string() : "";
                if (!response.isSuccessful()) continue;
                JsonNode root = objectMapper.readTree(body);
                String text = extractText(root);
                LabelResult parsed = parseLabelLine(text != null ? text : "", String.valueOf(d.getId()));
                if (parsed != null) {
                    applyLabel(parsed);
                    labeled++;
                }
            }
        }
        return labeled;
    }

    private JsonNode pollBatch(OkHttpClient client, ClaudeRuntimeConfig cfg, String batchesUrl, String batchId)
        throws Exception {
        for (int i = 0; i < 30; i++) {
            Request req = new Request.Builder()
                .url(batchesUrl + "/" + batchId)
                .addHeader("x-api-key", cfg.getApiKey())
                .addHeader("anthropic-version", cfg.getApiVersion())
                .addHeader("anthropic-beta", "message-batches-2024-09-24")
                .get()
                .build();
            try (Response response = client.newCall(req).execute()) {
                String body = response.body() != null ? response.body().string() : "";
                if (!response.isSuccessful()) return null;
                JsonNode node = objectMapper.readTree(body);
                String status = node.path("processing_status").asText();
                if ("ended".equals(status) || "canceled".equals(status) || "expired".equals(status)) {
                    return node;
                }
            }
            Thread.sleep(2_000L);
        }
        return null;
    }

    private void applyLabel(LabelResult parsed) {
        convDigestRepository.findById(parsed.convId()).ifPresent(row -> {
            row.setProjectHint(truncate(parsed.label(), 80));
            row.setHintConf(parsed.conf());
            row.setLabeledAt(LocalDateTime.now());
            row.setUpdatedAt(LocalDateTime.now());
            convDigestRepository.save(row);
        });
    }

    static LabelResult parseLabelLine(String text, String fallbackCid) {
        if (text == null || text.isBlank()) return null;
        for (String raw : text.split("\n")) {
            String line = raw.trim();
            Matcher m = LINE.matcher(line);
            if (m.matches()) {
                long id = Long.parseLong(m.group(1));
                String label = m.group(2).trim();
                int conf = Integer.parseInt(m.group(3));
                return new LabelResult(id, label, Math.max(1, Math.min(5, conf)));
            }
        }
        // single label without cid
        String first = text.trim().split("\n")[0].trim();
        if (first.contains("|")) {
            String[] parts = first.split("\\|");
            if (parts.length >= 2 && fallbackCid != null) {
                try {
                    long id = Long.parseLong(fallbackCid);
                    String label = parts.length == 2 ? parts[0].trim() : parts[1].trim();
                    int conf = parts.length >= 3 ? Integer.parseInt(parts[parts.length - 1].trim()) : 3;
                    if (parts.length == 2 && parts[0].matches("\\d+")) {
                        label = parts[1].trim();
                        conf = 3;
                    }
                    return new LabelResult(id, label, Math.max(1, Math.min(5, conf)));
                } catch (Exception ignored) {
                    return null;
                }
            }
        }
        return null;
    }

    private static String formatConversation(ConvDigest d) {
        return d.getId() + ": " + d.getChannel()
            + " people=" + nullToEmpty(d.getPeople())
            + " msgs=" + d.getMsgCount()
            + " " + d.getFirstAt() + ".." + d.getLastAt()
            + "\ndigest: " + nullToEmpty(d.getDigest());
    }

    private static String extractText(JsonNode messageOrRoot) {
        if (messageOrRoot == null || messageOrRoot.isMissingNode()) return null;
        JsonNode content = messageOrRoot.path("content");
        if (!content.isArray()) content = messageOrRoot.path("message").path("content");
        if (content.isArray()) {
            for (JsonNode block : content) {
                if ("text".equals(block.path("type").asText()) && block.has("text")) {
                    return block.path("text").asText();
                }
            }
        }
        return null;
    }

    private OkHttpClient httpClient() {
        int seconds = Math.max(30, apiTimeoutSeconds);
        return new OkHttpClient.Builder()
            .connectTimeout(seconds, TimeUnit.SECONDS)
            .readTimeout(seconds, TimeUnit.SECONDS)
            .writeTimeout(seconds, TimeUnit.SECONDS)
            .build();
    }

    private static String nullToEmpty(String s) {
        return s != null ? s : "";
    }

    private static String truncate(String s, int max) {
        if (s == null) return null;
        return s.length() <= max ? s : s.substring(0, max);
    }

    public record LabelResult(long convId, String label, int conf) {}
}
