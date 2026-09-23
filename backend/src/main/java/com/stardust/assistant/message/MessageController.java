package com.stardust.assistant.message;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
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
    private final MessageDateRepairService messageDateRepairService;
    private final WhatsAppPhoneRepairService whatsAppPhoneRepairService;

    @GetMapping("/email")
    @Operation(summary = "List stored email messages", description = "Latest 100 Exchange emails with AI analysis fields")
    public List<EmailMessageRecord> listEmailMessages() {
        return emailRepository.findTop100ByOrderByIngestedAtDesc();
    }

    @GetMapping("/whatsapp")
    @Operation(summary = "List stored WhatsApp messages", description = "Latest 500 WhatsApp messages by received time")
    public List<WhatsAppMessageRecord> listWhatsAppMessages() {
        return whatsAppRepository.findTop500ByOrderByReceivedAtDesc();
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

    @PostMapping("/repair-dates")
    @Operation(summary = "Repair message and task dates after DB migration")
    public Map<String, Object> repairDates(
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "50") int size
    ) {
        return messageDateRepairService.repairDates(page, size);
    }

    @PostMapping("/repair-whatsapp-phones")
    @Operation(summary = "Replace WhatsApp internal LID ids with real phone numbers on contacts and messages")
    public Map<String, Object> repairWhatsAppPhones() {
        return whatsAppPhoneRepairService.repairAll();
    }
}
