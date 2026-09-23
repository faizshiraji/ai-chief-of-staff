package com.stardust.assistant.connector;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.stardust.assistant.dto.IncomingMessage;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Map;

@RestController
@RequestMapping("/api/webhook")
@RequiredArgsConstructor
@Slf4j
@Tag(name = "WhatsApp Webhook", description = "Receives incoming WhatsApp messages from WATI or whatsapp-web.js bridge")
public class WhatsAppWebhookController {

    private final MessageProcessor messageProcessor;
    private final ObjectMapper objectMapper;

    @PostMapping("/whatsapp")
    @SecurityRequirements
    @Operation(summary = "Receive WhatsApp message", description = "WATI or whatsapp-web.js bridge POSTs new messages here — public endpoint")
    public Map<String, Object> receiveWhatsApp(@RequestBody String payload) {
        try {
            JsonNode root = objectMapper.readTree(payload);
            IncomingMessage msg = parsePayload(root);
            if (msg == null) {
                return Map.of("stored", false, "skipped", true);
            }

            // Bridge backfill: store immediately, analyze in background
            if (messageProcessor.ingestOnly(msg)) {
                log.info("WhatsApp message stored: {}", msg.getRawId());
                return Map.of("stored", true, "duplicate", false, "rawId", msg.getRawId());
            }
            log.debug("WhatsApp message already stored: {}", msg.getRawId());
            return Map.of("stored", false, "duplicate", true, "rawId", msg.getRawId());
        } catch (Exception e) {
            log.error("WhatsApp webhook error: {}", e.getMessage());
            return Map.of("stored", false, "error", e.getMessage() != null ? e.getMessage() : "webhook error");
        }
    }

    private IncomingMessage parsePayload(JsonNode root) {
        // whatsapp-web.js bridge: flat JSON with source, rawId, content
        if (root.has("source") && "whatsapp".equalsIgnoreCase(root.path("source").asText())) {
            String content = root.path("content").asText("");
            if (content.isBlank() && !root.path("hasMedia").asBoolean(false)) {
                log.info("Empty WhatsApp message — skipping");
                return null;
            }

            IncomingMessage msg = new IncomingMessage();
            msg.setSource("whatsapp");
            msg.setSenderPhone(root.path("senderPhone").asText());
            msg.setSenderName(root.path("senderName").asText());
            msg.setContent(content.isBlank() ? "[media message]" : content);
            msg.setHasMedia(root.path("hasMedia").asBoolean(false));
            String chatId = firstText(root, "chatId", "chat_id");
            if (chatId != null && !chatId.isBlank()) {
                msg.setChatId(chatId.trim());
            }
            if (root.has("isGroup") || root.has("is_group")) {
                msg.setIsGroup(root.path("isGroup").asBoolean(root.path("is_group").asBoolean(false)));
            }
            msg.setRawId(root.path("rawId").asText());
            msg.setReceivedAt(parseDateTime(root.path("receivedAt").asText(null)));
            return msg;
        }

        // WATI payload
        String text = root.path("text").path("body").asText("");
        if (text.isEmpty()) {
            log.info("Non-text WATI WhatsApp message — skipping");
            return null;
        }

        IncomingMessage msg = new IncomingMessage();
        msg.setSource("whatsapp");
        msg.setSenderPhone(root.path("waId").asText());
        msg.setSenderName(root.path("senderName").asText());
        msg.setContent(text);
        msg.setRawId("wa_" + root.path("id").asText());
        msg.setReceivedAt(LocalDateTime.now());
        return msg;
    }

    private LocalDateTime parseDateTime(String iso) {
        if (iso == null || iso.isBlank()) return LocalDateTime.now();
        try {
            return LocalDateTime.parse(iso, DateTimeFormatter.ISO_DATE_TIME);
        } catch (Exception e) {
            try {
                return java.time.Instant.parse(iso).atZone(java.time.ZoneId.systemDefault()).toLocalDateTime();
            } catch (Exception ignored) {
                return LocalDateTime.now();
            }
        }
    }

    private static String firstText(JsonNode root, String... fields) {
        for (String field : fields) {
            if (root.has(field) && !root.path(field).asText("").isBlank()) {
                return root.path(field).asText();
            }
        }
        return null;
    }

    @GetMapping("/whatsapp")
    @SecurityRequirements
    @Operation(summary = "Webhook verification", description = "WATI hub.challenge handshake — public endpoint")
    public String verify(@RequestParam("hub.challenge") String challenge) {
        return challenge;
    }
}
