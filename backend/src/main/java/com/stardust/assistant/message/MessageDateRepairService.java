package com.stardust.assistant.message;

import com.stardust.assistant.connector.exchange.ExchangeEwsService;
import com.stardust.assistant.connector.exchange.ExchangeSettings;
import com.stardust.assistant.connector.exchange.ExchangeSettingsService;
import com.stardust.assistant.task.Task;
import com.stardust.assistant.task.TaskRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class MessageDateRepairService {

    private static final String EXCHANGE_PREFIX = "exchange:";

    private final EmailMessageRepository emailRepository;
    private final WhatsAppMessageRepository whatsAppRepository;
    private final TaskRepository taskRepository;
    private final ExchangeEwsService exchangeEwsService;
    private final ExchangeSettingsService exchangeSettingsService;

    /**
     * Repair message received dates from Exchange (emails) and sync task dates from linked messages.
     *
     * @param page zero-based page among exchange-linked emails
     * @param size max emails to query from Exchange this call (avoid HTTP timeout)
     */
    @Transactional
    public Map<String, Object> repairDates(int page, int size) {
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), 200);

        Map<String, Object> result = new LinkedHashMap<>();
        ExchangeSettings settings = exchangeSettingsService.getActiveSettings();
        boolean exchangeEnabled = settings != null && settings.isEnabled();

        int emailsFixed = 0;
        int emailsFailed = 0;
        int emailsUnchanged = 0;

        if (exchangeEnabled) {
            long totalExchange = emailRepository.countByExternalIdStartingWith(EXCHANGE_PREFIX);
            List<EmailMessageRecord> batch = emailRepository.findByExternalIdStartingWithOrderByIdAsc(
                EXCHANGE_PREFIX, PageRequest.of(safePage, safeSize));

            for (EmailMessageRecord record : batch) {
                String itemId = extractExchangeItemId(record.getExternalId());
                if (itemId == null) {
                    emailsFailed++;
                    continue;
                }
                try {
                    LocalDateTime exchangeReceived = exchangeEwsService.fetchMessageReceivedAt(settings, itemId);
                    if (exchangeReceived == null) {
                        emailsFailed++;
                        continue;
                    }
                    if (sameInstant(record.getReceivedAt(), exchangeReceived)) {
                        emailsUnchanged++;
                        continue;
                    }
                    applyReceivedAt(record, exchangeReceived);
                    emailRepository.save(record);
                    emailsFixed++;
                } catch (Exception e) {
                    emailsFailed++;
                    log.debug("Date repair failed for email #{}: {}", record.getId(), e.getMessage());
                }
            }

            result.put("totalExchangeEmails", totalExchange);
            result.put("nextPage", safePage + 1);
            result.put("hasMore", (long) (safePage + 1) * safeSize < totalExchange);
        } else {
            result.put("exchangeSkipped", true);
            result.put("exchangeSkipReason", "Exchange is not enabled — only task dates were synced from stored messages");
        }

        int tasksFixed = repairTaskDates();

        result.put("emailsFixed", emailsFixed);
        result.put("emailsUnchanged", emailsUnchanged);
        result.put("emailsFailed", emailsFailed);
        result.put("tasksFixed", tasksFixed);
        result.put("page", safePage);
        result.put("size", safeSize);
        return result;
    }

    private int repairTaskDates() {
        int fixed = 0;
        for (Task task : taskRepository.findAll()) {
            LocalDateTime messageReceived = loadMessageReceivedAt(task);
            if (messageReceived == null) {
                continue;
            }
            boolean changed = false;
            if (!sameInstant(task.getSourceReceivedAt(), messageReceived)) {
                task.setSourceReceivedAt(messageReceived);
                changed = true;
            }
            if (shouldAlignCreatedAt(task.getCreatedAt(), messageReceived)) {
                task.setCreatedAt(messageReceived);
                changed = true;
            }
            if (changed) {
                taskRepository.save(task);
                fixed++;
            }
        }
        return fixed;
    }

    private LocalDateTime loadMessageReceivedAt(Task task) {
        if (task.getMessageRecordId() == null || task.getMessageSource() == null) {
            return null;
        }
        if ("WHATSAPP".equalsIgnoreCase(task.getMessageSource())) {
            return whatsAppRepository.findById(task.getMessageRecordId())
                .map(WhatsAppMessageRecord::getReceivedAt)
                .orElse(null);
        }
        return emailRepository.findById(task.getMessageRecordId())
            .map(EmailMessageRecord::getReceivedAt)
            .orElse(null);
    }

    private static boolean shouldAlignCreatedAt(LocalDateTime createdAt, LocalDateTime messageReceived) {
        if (createdAt == null || messageReceived == null) {
            return false;
        }
        // Task created long after the message usually means DB migration / re-import, not a real task time.
        return Duration.between(messageReceived, createdAt).toHours() > 1;
    }

    private static void applyReceivedAt(EmailMessageRecord record, LocalDateTime received) {
        record.setReceivedAt(received);
        record.setHourOfDay(received.getHour());
        record.setDayOfWeek(received.getDayOfWeek().getValue());
    }

    private static String extractExchangeItemId(String externalId) {
        if (externalId == null || !externalId.startsWith(EXCHANGE_PREFIX)) {
            return null;
        }
        String itemId = externalId.substring(EXCHANGE_PREFIX.length()).trim();
        return itemId.isEmpty() ? null : itemId;
    }

    private static boolean sameInstant(LocalDateTime a, LocalDateTime b) {
        if (a == null && b == null) return true;
        if (a == null || b == null) return false;
        return a.equals(b);
    }
}
