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
    public void receiveWhatsApp(@RequestBody String payload) {
        try {
            JsonNode root = objectMapper.readTree(payload);
            IncomingMessage msg = parsePayload(root);
            if (msg == null) return;

            messageProcessor.processAndAnalyze(msg);
        } catch (Exception e) {
            log.error("WhatsApp webhook error: {}", e.getMessage());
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

    @GetMapping("/whatsapp")
    @SecurityRequirements
    @Operation(summary = "Webhook verification", description = "WATI hub.challenge handshake — public endpoint")
    public String verify(@RequestParam("hub.challenge") String challenge) {
        return challenge;
    }
}
