package com.stardust.assistant.register;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.stardust.assistant.contact.Contact;
import com.stardust.assistant.contact.ContactRepository;
import com.stardust.assistant.message.MessageStoreService;
import com.stardust.assistant.settings.claude.ClaudeRuntimeConfig;
import com.stardust.assistant.settings.claude.ClaudeSettings;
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

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.TimeUnit;

@Service
@RequiredArgsConstructor
@Slf4j
public class RegisterConsolidationService {

    private final ProjectPacketQuery projectPacketQuery;
    private final ProjectRepository projectRepository;
    private final RegisterRunRepository registerRunRepository;
    private final ContactRepository contactRepository;
    private final ClaudeSettingsService claudeSettingsService;
    private final RegisterPromptLoader promptLoader;
    private final ObjectMapper objectMapper;

    @Value("${claude.api.timeout-seconds:120}")
    private int apiTimeoutSeconds;

    @Transactional
    public RegisterRun consolidate() {
        ClaudeRuntimeConfig cfg = claudeSettingsService.getRuntimeConfig();
        ClaudeSettings settings = claudeSettingsService.getOrCreate();
        String model = firstNonBlank(settings.getRegisterModel(), cfg.getSonnetModel());

        RegisterRun run = new RegisterRun();
        run.setRunType("WEEKLY");
        run.setRunAt(LocalDateTime.now());
        run.setModel(model);

        if (!cfg.isConfigured()) {
            log.info("Register consolidation skipped — Claude not configured");
            return registerRunRepository.save(run);
        }

        List<ProjectPacketQuery.ProjectPacket> packets = projectPacketQuery.buildPackets().stream()
            .filter(p -> needsReview(p.projectHint()))
            .toList();
        if (packets.isEmpty()) {
            log.info("Register consolidation — no projects touched since reviewed_at");
            return registerRunRepository.save(run);
        }

        List<String> allNames = projectRepository.findAll().stream()
            .map(Project::getName)
            .filter(n -> n != null && !n.isBlank())
            .toList();

        try {
            ObjectNode requestMap = objectMapper.createObjectNode();
            requestMap.put("model", model);
            requestMap.put("max_tokens", 4000);
            ArrayNode system = requestMap.putArray("system");
            ObjectNode sys = system.addObject();
            sys.put("type", "text");
            sys.put("text", promptLoader.consolidateSystemPrompt());
            ArrayNode messages = requestMap.putArray("messages");
            ObjectNode user = messages.addObject();
            user.put("role", "user");
            user.put("content", "All known project names: " + String.join(", ", allNames)
                + "\n\nPackets touched since last review:\n"
                + objectMapper.writeValueAsString(packets));

            int seconds = Math.max(30, apiTimeoutSeconds);
            OkHttpClient client = new OkHttpClient.Builder()
                .connectTimeout(seconds, TimeUnit.SECONDS)
                .readTimeout(seconds, TimeUnit.SECONDS)
                .writeTimeout(seconds, TimeUnit.SECONDS)
                .build();
            Request request = new Request.Builder()
                .url(cfg.getApiUrl())
                .addHeader("x-api-key", cfg.getApiKey())
                .addHeader("anthropic-version", cfg.getApiVersion())
                .addHeader("Content-Type", "application/json")
                .post(RequestBody.create(objectMapper.writeValueAsString(requestMap), MediaType.get("application/json")))
                .build();

            try (Response response = client.newCall(request).execute()) {
                String body = response.body() != null ? response.body().string() : "";
                if (!response.isSuccessful()) {
                    log.error("Consolidation HTTP {} — {}", response.code(), truncate(body, 300));
                    return registerRunRepository.save(run);
                }
                JsonNode root = objectMapper.readTree(body);
                run.setInputTokens(root.path("usage").path("input_tokens").asInt(0));
                run.setOutputTokens(root.path("usage").path("output_tokens").asInt(0));
                run.setCostUsd(MessageStoreService.estimateCost(model, run.getInputTokens(), run.getOutputTokens()));
                applyJson(extractText(root));
            }
        } catch (Exception e) {
            log.error("Register consolidation failed: {}", e.getMessage());
        }
        return registerRunRepository.save(run);
    }

    private boolean needsReview(String projectHint) {
        return projectRepository.findByNameIgnoreCase(projectHint)
            .map(p -> p.getReviewedAt() == null
                || (p.getLastUpdateAt() != null && p.getReviewedAt().toLocalDate().isBefore(p.getLastUpdateAt())))
            .orElse(true);
    }

    void applyJson(String text) throws Exception {
        if (text == null || text.isBlank()) return;
        String cleaned = text.trim();
        if (cleaned.startsWith("```")) {
            int nl = cleaned.indexOf('\n');
            if (nl > 0) cleaned = cleaned.substring(nl + 1);
            if (cleaned.endsWith("```")) cleaned = cleaned.substring(0, cleaned.length() - 3);
        }
        int start = cleaned.indexOf('[');
        int end = cleaned.lastIndexOf(']');
        if (start >= 0 && end > start) {
            cleaned = cleaned.substring(start, end + 1);
        }
        JsonNode arr = objectMapper.readTree(cleaned);
        if (!arr.isArray()) return;
        LocalDateTime now = LocalDateTime.now();
        for (JsonNode node : arr) {
            String name = node.path("name").asText(null);
            if (name == null || name.isBlank()) continue;
            Project project = projectRepository.findByNameIgnoreCase(name).orElseGet(Project::new);
            project.setName(truncate(name, 160));
            if (node.path("aliases").isArray()) {
                StringBuilder aliases = new StringBuilder();
                for (JsonNode a : node.path("aliases")) {
                    if (!aliases.isEmpty()) aliases.append(',');
                    aliases.append(a.asText());
                }
                project.setAliases(aliases.toString());
            }
            project.setPriority(truncate(node.path("priority").asText(null), 2));
            project.setStatus(truncate(node.path("status").asText("active"), 10));
            project.setStartAt(parseDate(node.path("start_at").asText(null)));
            project.setLastUpdateAt(parseDate(node.path("last_update_at").asText(null)));
            project.setLastUpdate(truncate(node.path("last_update").asText(null), 200));
            project.setNextAction(truncate(node.path("next_action").asText(null), 150));
            project.setJiraProjectKey(truncate(node.path("jira_project_key").asText(null), 32));
            project.setUncertain(node.path("uncertain").asBoolean(false));
            String ownerName = node.path("owner_name").asText(null);
            if (ownerName != null && !ownerName.isBlank()) {
                contactRepository.findAll().stream()
                    .filter(c -> c.getName() != null && c.getName().equalsIgnoreCase(ownerName.trim()))
                    .map(Contact::getId)
                    .findFirst()
                    .ifPresent(project::setOwnerContactId);
            }
            project.setReviewedAt(now);
            projectRepository.save(project);
        }
    }

    private static LocalDate parseDate(String raw) {
        if (raw == null || raw.isBlank() || "null".equalsIgnoreCase(raw)) return null;
        try {
            return LocalDate.parse(raw.substring(0, Math.min(10, raw.length())));
        } catch (Exception e) {
            return null;
        }
    }

    private static String extractText(JsonNode root) {
        JsonNode content = root.path("content");
        if (content.isArray()) {
            for (JsonNode block : content) {
                if ("text".equals(block.path("type").asText())) {
                    return block.path("text").asText();
                }
            }
        }
        return null;
    }

    private static String firstNonBlank(String a, String b) {
        if (a != null && !a.isBlank()) return a;
        return b;
    }

    private static String truncate(String s, int max) {
        if (s == null) return null;
        return s.length() <= max ? s : s.substring(0, max);
    }
}
