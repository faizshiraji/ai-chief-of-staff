package com.stardust.assistant.connector;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.stardust.assistant.dto.IncomingMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;

/**
 * WhatsApp webhook — receives messages from whatsapp-web.js bridge (Node.js)
 *
 * Flow:
 *   WhatsApp ──► whatsapp-web.js (Node, port 3000) ──► POST here ──► ClaudeService
 */
@RestController
@RequestMapping("/api/webhook/whatsapp")
@RequiredArgsConstructor
@Slf4j
public class WhatsAppWebhookController {

    private final MessageProcessor messageProcessor;
    private final ObjectMapper objectMapper;

    private boolean bridgeConnected = false;
    private String  bridgePhone     = null;

    // whatsapp-web.js bridge থেকে incoming message
    @PostMapping
    public ResponseEntity<Void> receiveMessage(@RequestBody String payload) {
        try {
            JsonNode root = objectMapper.readTree(payload);

            String content = root.path("content").asText();
            if (content.isBlank()) {
                log.debug("Empty or media-only WhatsApp message — skipping");
                return ResponseEntity.ok().build();
            }

            IncomingMessage msg = new IncomingMessage();
            msg.setSource("whatsapp");
            msg.setSenderPhone(root.path("senderPhone").asText());
            msg.setSenderName(root.path("senderName").asText());
            msg.setContent(content);
            msg.setRawId(root.path("rawId").asText());
            msg.setReceivedAt(LocalDateTime.now());

            log.info("[WhatsApp] Message from {} ({}): {}",
                msg.getSenderName(), msg.getSenderPhone(),
                content.length() > 60 ? content.substring(0, 60) + "..." : content);

            messageProcessor.processAndAnalyze(msg);

            return ResponseEntity.ok().build();

        } catch (Exception e) {
            log.error("[WhatsApp] Webhook error: {}", e.getMessage());
            return ResponseEntity.internalServerError().build();
        }
    }

    // Bridge connection/disconnection events
    @PostMapping("/status")
    public ResponseEntity<Void> bridgeStatus(@RequestBody String payload) {
        try {
            JsonNode root = objectMapper.readTree(payload);
            String event = root.path("event").asText();

            if ("CONNECTED".equals(event)) {
                bridgeConnected = true;
                bridgePhone     = root.path("phone").asText();
                log.info("[WhatsApp] ✅ Bridge connected — phone: {}", bridgePhone);
            } else if ("DISCONNECTED".equals(event)) {
                bridgeConnected = false;
                log.warn("[WhatsApp] ❌ Bridge disconnected — reason: {}", root.path("reason").asText());
            }
        } catch (Exception ignored) {}
        return ResponseEntity.ok().build();
    }

    // Frontend এ bridge status দেখানোর জন্য
    @GetMapping("/status")
    public ResponseEntity<?> getStatus() {
        return ResponseEntity.ok(java.util.Map.of(
            "connected", bridgeConnected,
            "phone", bridgePhone != null ? bridgePhone : ""
        ));
    }
}
