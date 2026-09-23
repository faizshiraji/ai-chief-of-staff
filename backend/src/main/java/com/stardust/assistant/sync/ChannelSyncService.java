package com.stardust.assistant.sync;

import com.stardust.assistant.calendar.CalendarEventRepository;
import com.stardust.assistant.connector.exchange.ExchangeCalendarSyncService;
import com.stardust.assistant.connector.exchange.ExchangeConnector;
import com.stardust.assistant.connector.exchange.ExchangeSettings;
import com.stardust.assistant.connector.exchange.ExchangeSettingsService;
import com.stardust.assistant.connector.jira.JiraIssueRepository;
import com.stardust.assistant.connector.jira.JiraSettingsService;
import com.stardust.assistant.connector.jira.JiraSyncService;
import com.stardust.assistant.intelligence.UnknownSenderSyncService;
import com.stardust.assistant.message.EmailMessageRepository;
import com.stardust.assistant.message.WhatsAppMessageRepository;
import com.stardust.assistant.notification.WhatsAppOutboundService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class ChannelSyncService {

    private final WhatsAppOutboundService whatsAppOutboundService;
    private final ExchangeConnector exchangeConnector;
    private final ExchangeSettingsService exchangeSettingsService;
    private final ExchangeCalendarSyncService calendarSyncService;
    private final JiraSyncService jiraSyncService;
    private final JiraSettingsService jiraSettingsService;
    private final UnknownSenderSyncService unknownSenderSyncService;
    private final EmailMessageRepository emailRepository;
    private final WhatsAppMessageRepository whatsAppRepository;
    private final CalendarEventRepository calendarEventRepository;
    private final JiraIssueRepository jiraIssueRepository;

    public ChannelSyncReportDto syncAll() {
        long started = System.currentTimeMillis();
        LocalDateTime syncedAt = LocalDateTime.now();

        ChannelSyncResultDto whatsApp = syncWhatsApp();
        ChannelSyncResultDto mail = syncExchangeMail();
        ChannelSyncResultDto calendar = syncExchangeCalendar();
        ChannelSyncResultDto jira = syncJira();
        ChannelSyncResultDto unknownSenders = syncUnknownSenders();

        boolean allSucceeded = java.util.List.of(whatsApp, mail, calendar, jira, unknownSenders).stream()
            .noneMatch(c -> "ERROR".equals(c.getStatus()));

        Map<String, Object> totals = new LinkedHashMap<>();
        totals.put("emails", emailRepository.count());
        totals.put("whatsappMessages", whatsAppRepository.count());
        totals.put("calendarEvents", calendarEventRepository.count());
        totals.put("jiraIssues", jiraIssueRepository.count());

        return ChannelSyncReportDto.builder()
            .syncedAt(syncedAt)
            .allSucceeded(allSucceeded)
            .totalDurationMs(System.currentTimeMillis() - started)
            .channels(java.util.List.of(whatsApp, mail, calendar, jira, unknownSenders))
            .totals(totals)
            .build();
    }

    private ChannelSyncResultDto syncWhatsApp() {
        long start = System.currentTimeMillis();
        Map<String, Object> stats = new LinkedHashMap<>();
        try {
            if (!whatsAppOutboundService.isBridgeReachable()) {
                return ChannelSyncResultDto.builder()
                    .channel("WHATSAPP")
                    .status("SKIPPED")
                    .message("WhatsApp bridge is not reachable")
                    .stats(stats)
                    .durationMs(System.currentTimeMillis() - start)
                    .build();
            }
            if (!whatsAppOutboundService.isBridgeConnected()) {
                return ChannelSyncResultDto.builder()
                    .channel("WHATSAPP")
                    .status("SKIPPED")
                    .message("WhatsApp is not connected — scan QR in bridge first")
                    .stats(stats)
                    .durationMs(System.currentTimeMillis() - start)
                    .build();
            }

            // Incremental sync — do not clear bridge cache (force re-imports thousands of messages).
            WhatsAppOutboundService.SyncResult result = whatsAppOutboundService.syncMessages(false);
            stats.put("messagesSynced", result.messagesSynced());
            stats.put("trackedIds", result.trackedIds());
            stats.put("dbTotal", whatsAppRepository.count());

            return ChannelSyncResultDto.builder()
                .channel("WHATSAPP")
                .status(result.success() ? "SUCCESS" : "ERROR")
                .message(result.success()
                    ? "Synced " + result.messagesSynced() + " WhatsApp message(s)"
                    : (result.error() != null ? result.error() : "WhatsApp sync failed"))
                .stats(stats)
                .durationMs(System.currentTimeMillis() - start)
                .build();
        } catch (Exception e) {
            log.error("WhatsApp sync error: {}", e.getMessage());
            return ChannelSyncResultDto.builder()
                .channel("WHATSAPP")
                .status("ERROR")
                .message(e.getMessage())
                .stats(stats)
                .durationMs(System.currentTimeMillis() - start)
                .build();
        }
    }

    private ChannelSyncResultDto syncExchangeMail() {
        long start = System.currentTimeMillis();
        Map<String, Object> stats = new LinkedHashMap<>();
        try {
            ExchangeSettings settings = exchangeSettingsService.getActiveSettings();
            if (settings == null) {
                return ChannelSyncResultDto.builder()
                    .channel("EXCHANGE_MAIL")
                    .status("SKIPPED")
                    .message("Exchange is not configured or disabled")
                    .stats(stats)
                    .durationMs(System.currentTimeMillis() - start)
                    .build();
            }

            ExchangeConnector.MailSyncSnapshot snapshot = exchangeConnector.scheduleInboxSync();
            stats.put("dbTotal", snapshot.dbTotal());
            if (snapshot.serverTotal() != null) {
                stats.put("serverTotal", snapshot.serverTotal());
            }

            String message = "Inbox backfill scheduled — " + snapshot.dbTotal() + " email(s) in database";
            if (snapshot.serverTotal() != null) {
                message += ", " + snapshot.serverTotal() + " on server";
            }

            return ChannelSyncResultDto.builder()
                .channel("EXCHANGE_MAIL")
                .status("SUCCESS")
                .message(message)
                .stats(stats)
                .durationMs(System.currentTimeMillis() - start)
                .build();
        } catch (Exception e) {
            log.error("Exchange mail sync error: {}", e.getMessage());
            return ChannelSyncResultDto.builder()
                .channel("EXCHANGE_MAIL")
                .status("ERROR")
                .message(e.getMessage())
                .stats(stats)
                .durationMs(System.currentTimeMillis() - start)
                .build();
        }
    }

    private ChannelSyncResultDto syncExchangeCalendar() {
        long start = System.currentTimeMillis();
        Map<String, Object> stats = new LinkedHashMap<>();
        try {
            ExchangeSettings settings = exchangeSettingsService.getActiveSettings();
            if (settings == null) {
                return ChannelSyncResultDto.builder()
                    .channel("EXCHANGE_CALENDAR")
                    .status("SKIPPED")
                    .message("Exchange is not configured or disabled")
                    .stats(stats)
                    .durationMs(System.currentTimeMillis() - start)
                    .build();
            }

            ExchangeCalendarSyncService.SyncResult result = calendarSyncService.syncNow();
            stats.put("synced", result.synced());
            stats.put("totalFetched", result.totalFetched());
            stats.put("mailbox", result.mailbox());
            stats.put("dbTotal", calendarEventRepository.count());

            return ChannelSyncResultDto.builder()
                .channel("EXCHANGE_CALENDAR")
                .status(result.success() ? "SUCCESS" : "ERROR")
                .message(result.message())
                .stats(stats)
                .durationMs(System.currentTimeMillis() - start)
                .build();
        } catch (Exception e) {
            log.error("Exchange calendar sync error: {}", e.getMessage());
            return ChannelSyncResultDto.builder()
                .channel("EXCHANGE_CALENDAR")
                .status("ERROR")
                .message(e.getMessage())
                .stats(stats)
                .durationMs(System.currentTimeMillis() - start)
                .build();
        }
    }

    private ChannelSyncResultDto syncJira() {
        long start = System.currentTimeMillis();
        Map<String, Object> stats = new LinkedHashMap<>();
        try {
            if (jiraSettingsService.getActiveSettings() == null) {
                return ChannelSyncResultDto.builder()
                    .channel("JIRA")
                    .status("SKIPPED")
                    .message("Jira is not configured or disabled")
                    .stats(stats)
                    .durationMs(System.currentTimeMillis() - start)
                    .build();
            }

            JiraSyncService.SyncResult result = jiraSyncService.syncNow();
            stats.put("synced", result.synced());
            stats.put("created", result.created());
            stats.put("updated", result.updated());
            stats.put("tasksLinked", result.tasksLinked());
            stats.put("dbTotal", jiraIssueRepository.count());

            return ChannelSyncResultDto.builder()
                .channel("JIRA")
                .status("SUCCESS")
                .message("Synced " + result.synced() + " open issue(s) — "
                    + result.created() + " new, " + result.updated() + " updated")
                .stats(stats)
                .durationMs(System.currentTimeMillis() - start)
                .build();
        } catch (IllegalStateException e) {
            return ChannelSyncResultDto.builder()
                .channel("JIRA")
                .status("SKIPPED")
                .message(e.getMessage())
                .stats(stats)
                .durationMs(System.currentTimeMillis() - start)
                .build();
        } catch (Exception e) {
            log.error("Jira sync error: {}", e.getMessage());
            return ChannelSyncResultDto.builder()
                .channel("JIRA")
                .status("ERROR")
                .message(e.getMessage())
                .stats(stats)
                .durationMs(System.currentTimeMillis() - start)
                .build();
        }
    }

    private ChannelSyncResultDto syncUnknownSenders() {
        long start = System.currentTimeMillis();
        Map<String, Object> stats = new LinkedHashMap<>();
        try {
            Map<String, Object> result = unknownSenderSyncService.syncPending();
            stats.putAll(result);

            int autoLinked = ((Number) result.getOrDefault("autoLinked", 0)).intValue();
            int suggestionsUpdated = ((Number) result.getOrDefault("suggestionsUpdated", 0)).intValue();
            long remaining = ((Number) result.getOrDefault("remaining", 0)).longValue();

            String message = autoLinked + " auto-linked, " + suggestionsUpdated + " suggestion(s) updated";
            if (remaining > 0) {
                message += ", " + remaining + " still pending review";
            }

            return ChannelSyncResultDto.builder()
                .channel("UNKNOWN_SENDERS")
                .status("SUCCESS")
                .message(message)
                .stats(stats)
                .durationMs(System.currentTimeMillis() - start)
                .build();
        } catch (Exception e) {
            log.error("Unknown sender sync error: {}", e.getMessage());
            return ChannelSyncResultDto.builder()
                .channel("UNKNOWN_SENDERS")
                .status("ERROR")
                .message(e.getMessage())
                .stats(stats)
                .durationMs(System.currentTimeMillis() - start)
                .build();
        }
    }
}
