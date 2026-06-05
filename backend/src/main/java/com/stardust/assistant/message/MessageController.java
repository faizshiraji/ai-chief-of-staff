package com.stardust.assistant.message;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/messages")
@RequiredArgsConstructor
@Tag(name = "Messages", description = "Stored email and WhatsApp messages for inbox and data analysis")
public class MessageController {

    private final EmailMessageRepository emailRepository;
    private final WhatsAppMessageRepository whatsAppRepository;
    private final MessageAnalyticsService analyticsService;

    @GetMapping("/email")
    @Operation(summary = "List stored email messages", description = "Latest 100 Exchange emails with AI analysis fields")
    public List<EmailMessageRecord> listEmailMessages() {
        return emailRepository.findTop100ByOrderByIngestedAtDesc();
    }

    @GetMapping("/whatsapp")
    @Operation(summary = "List stored WhatsApp messages", description = "Latest 100 WhatsApp messages with AI analysis fields")
    public List<WhatsAppMessageRecord> listWhatsAppMessages() {
        return whatsAppRepository.findTop100ByOrderByIngestedAtDesc();
    }

    @GetMapping("/stats")
    @Operation(summary = "Message statistics", description = "Counts for data science dashboards")
    public Map<String, Object> stats() {
        Map<String, Object> stats = new HashMap<>();
        stats.put("emailCount", emailRepository.count());
        stats.put("whatsappCount", whatsAppRepository.count());
        stats.put("totalCount", emailRepository.count() + whatsAppRepository.count());
        return stats;
    }

    @GetMapping("/analytics")
    @Operation(summary = "Data science analytics", description = "Aggregated metrics: urgency, temporal patterns, cost, latency, text stats")
    public Map<String, Object> analytics() {
        return analyticsService.buildAnalytics();
    }
}
