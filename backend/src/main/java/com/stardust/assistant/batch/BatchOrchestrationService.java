package com.stardust.assistant.batch;

import com.stardust.assistant.ai.ContentExtractService;
import com.stardust.assistant.ai.DeferredAnalysis;
import com.stardust.assistant.ai.DeferredAnalysisRepository;
import com.stardust.assistant.ai.DeferredAnalysisService;
import com.stardust.assistant.audit.AuditService;
import com.stardust.assistant.dto.AiAnalysisResult;
import com.stardust.assistant.cache.ContactListCacheService;
import com.stardust.assistant.contact.Contact;
import com.stardust.assistant.contact.ContactRepository;
import com.stardust.assistant.connector.MessageProcessor;
import com.stardust.assistant.dto.AiAnalysisResult;
import com.stardust.assistant.dto.IncomingMessage;
import com.stardust.assistant.intelligence.SenderIntelligenceService;
import com.stardust.assistant.memory.ContactMemoryService;
import com.stardust.assistant.message.EmailMessageRecord;
import com.stardust.assistant.message.EmailMessageRepository;
import com.stardust.assistant.message.WhatsAppMessageRecord;
import com.stardust.assistant.message.WhatsAppMessageRepository;
import com.stardust.assistant.profile.UserPreferencesService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Service
@RequiredArgsConstructor
@Slf4j
public class BatchOrchestrationService {

    private static final Set<String> REPROCESS_STATUSES = Set.of(
        "PENDING", "PENDING_DEFERRED", "API_ERROR", "API_KEY_MISSING", "COST_LIMIT",
        "AI_PAUSED", "PARSE_ERROR", "FALLBACK"
    );

    private final DeferredAnalysisRepository deferredRepository;
    private final DeferredAnalysisService deferredAnalysisService;
    private final EmailMessageRepository emailRepository;
    private final WhatsAppMessageRepository whatsAppRepository;
    private final ContactRepository contactRepository;
    private final ContactMemoryService contactMemoryService;
    private final ContactListCacheService contactListCacheService;
    private final UserPreferencesService userPreferencesService;
    private final MessageProcessor messageProcessor;
    private final ContentExtractService contentExtractService;
    private final SenderIntelligenceService senderIntelligenceService;
    private final AuditService auditService;

    public BatchRunReport run(int messageLimit, boolean reanalyzeAll) {
        String batchId = "manual-batch-" + System.currentTimeMillis();
        BatchRunReport report = new BatchRunReport();
        report.setBatchId(batchId);

        auditService.log("BATCH_STARTED", "BATCH", 1L,
            "Batch run started — limit " + messageLimit + ", reanalyzeAll=" + reanalyzeAll);

        try {
            warmCaches(report);
            refreshContactMemories(report);
            processDeferredQueue(report, batchId);
            reanalyzeStoredMessages(report, messageLimit, reanalyzeAll);

            report.setFinishedAt(LocalDateTime.now());
            report.setMessage(String.format(
                "Done — analyzed %d, deferred %d, memories %d, tasks %d, cost $%s",
                report.getMessagesAnalyzed(), report.getDeferredProcessed(),
                report.getContactMemoriesRefreshed(), report.getTasksCreated(),
                report.getEstimatedCostUsd()));

            auditService.log("BATCH_COMPLETED", "BATCH", 1L, report.getMessage());
            report.setRecentAudit(auditService.list(null, 50));
        } catch (Exception e) {
            log.error("Batch run failed: {}", e.getMessage(), e);
            report.setSuccess(false);
            report.setMessage("Batch failed: " + e.getMessage());
            report.setFinishedAt(LocalDateTime.now());
            auditService.log("BATCH_FAILED", "BATCH", 1L, e.getMessage());
        }

        return report;
    }

    private void warmCaches(BatchRunReport report) {
        contactListCacheService.invalidate();
        String fullList = contactListCacheService.buildFullContactListJson();
        String prefsSnippet = userPreferencesService.buildPromptSnippet();

        report.getCacheWarmup().put("contactListChars", fullList.length());
        report.getCacheWarmup().put("userPrefsChars", prefsSnippet.length());
        report.getCacheWarmup().put("contactListVersion", contactListCacheService.getVersion());

        addAction(report, "CACHE_WARM", "SYSTEM", null,
            "Warmed contact list + user profile prompt cache", "ok");
    }

    private void refreshContactMemories(BatchRunReport report) {
        List<Contact> contacts = contactRepository.findByActiveTrue();
        int count = 0;
        for (Contact c : contacts) {
            contactMemoryService.refreshBrief(c.getId());
            count++;
            addAction(report, "MEMORY_REFRESH", "CONTACT", c.getId(),
                "Refreshed relationship brief", c.getName());
        }
        report.setContactMemoriesRefreshed(count);
    }

    private void processDeferredQueue(BatchRunReport report, String batchId) {
        List<DeferredAnalysis> queued = deferredRepository.findByStatusOrderByCreatedAtAsc("QUEUED");
        int processed = 0;
        for (DeferredAnalysis item : queued) {
            try {
                deferredAnalysisService.processOnePublic(item, batchId);
                if ("PROCESSED".equals(item.getStatus())) {
                    processed++;
                    addAction(report, "DEFERRED_ANALYZED", "MESSAGE", item.getMessageRecordId(),
                        "Deferred queue item processed", "ok");
                } else if ("FAILED".equals(item.getStatus())) {
                    report.setMessagesFailed(report.getMessagesFailed() + 1);
                    addAction(report, "DEFERRED_FAILED", "MESSAGE", item.getMessageRecordId(),
                        "Deferred item failed", "failed");
                }
            } catch (Exception e) {
                report.setMessagesFailed(report.getMessagesFailed() + 1);
                addAction(report, "DEFERRED_FAILED", "MESSAGE", item.getMessageRecordId(),
                    e.getMessage(), "failed");
            }
        }
        report.setDeferredProcessed(processed);
    }

    private void reanalyzeStoredMessages(BatchRunReport report, int limit, boolean reanalyzeAll) {
        List<MessageTarget> targets = new ArrayList<>();

        for (EmailMessageRecord m : emailRepository.findTop500ByOrderByIngestedAtDesc()) {
            if (shouldReprocess(m.getAnalysisStatus(), reanalyzeAll)) {
                targets.add(new MessageTarget(m.getId(), "exchange", toIncoming(m)));
            }
        }
        for (WhatsAppMessageRecord m : whatsAppRepository.findTop500ByOrderByIngestedAtDesc()) {
            if (shouldReprocess(m.getAnalysisStatus(), reanalyzeAll)) {
                targets.add(new MessageTarget(m.getId(), "whatsapp", toIncoming(m)));
            }
        }

        int processed = 0;
        for (MessageTarget target : targets) {
            if (processed >= limit) {
                report.setMessagesSkipped(report.getMessagesSkipped() + (targets.size() - processed));
                break;
            }
            try {
                IncomingMessage raw = target.message();
                IncomingMessage prepared = prepareForAnalysis(raw);
                Contact sender = senderIntelligenceService.resolve(raw).contact();

                AiAnalysisResult analysis = messageProcessor.reanalyzeExisting(
                    target.recordId(), raw, prepared, sender);

                processed++;
                report.setMessagesAnalyzed(processed);
                if (analysis.getEstimatedCostUsd() != null) {
                    report.setEstimatedCostUsd(report.getEstimatedCostUsd().add(analysis.getEstimatedCostUsd()));
                }
                if (analysis.getDraftReply() != null && !analysis.getDraftReply().isBlank()) {
                    report.setDraftsCreated(report.getDraftsCreated() + 1);
                }
                addAction(report, "MESSAGE_ANALYZED", "MESSAGE", target.recordId(),
                    analysis.getUrgency() + " — " + truncate(analysis.getSummary(), 80),
                    analysis.getSuggestedAction() + " via " + analysis.getModelUsed());

            } catch (Exception e) {
                report.setMessagesFailed(report.getMessagesFailed() + 1);
                addAction(report, "MESSAGE_FAILED", "MESSAGE", target.recordId(),
                    e.getMessage(), "failed");
            }
        }
    }

    private boolean shouldReprocess(String status, boolean reanalyzeAll) {
        if (reanalyzeAll) return true;
        if (status == null || status.isBlank()) return true;
        if (REPROCESS_STATUSES.contains(status.toUpperCase(Locale.ROOT))) return true;
        return status.toUpperCase(Locale.ROOT).startsWith("API_ERROR");
    }

    private IncomingMessage prepareForAnalysis(IncomingMessage message) {
        IncomingMessage copy = new IncomingMessage();
        copy.setSource(message.getSource());
        copy.setSenderEmail(message.getSenderEmail());
        copy.setSenderPhone(message.getSenderPhone());
        copy.setSenderName(message.getSenderName());
        copy.setSubject(message.getSubject());
        copy.setContent(contentExtractService.prepareForAnalysis(message));
        copy.setReceivedAt(message.getReceivedAt());
        copy.setRawId(message.getRawId());
        copy.setHasMedia(message.isHasMedia());
        return copy;
    }

    private static IncomingMessage toIncoming(EmailMessageRecord m) {
        IncomingMessage msg = new IncomingMessage();
        msg.setSource("exchange");
        msg.setSenderEmail(m.getSenderEmail());
        msg.setSenderName(m.getSenderName());
        msg.setSubject(m.getSubject());
        msg.setContent(m.getBodyText());
        msg.setRawId(m.getExternalId());
        msg.setReceivedAt(m.getReceivedAt() != null ? m.getReceivedAt() : m.getIngestedAt());
        return msg;
    }

    private static IncomingMessage toIncoming(WhatsAppMessageRecord m) {
        IncomingMessage msg = new IncomingMessage();
        msg.setSource("whatsapp");
        msg.setSenderPhone(m.getSenderPhone());
        msg.setSenderName(m.getSenderName());
        msg.setContent(m.getBodyText());
        msg.setRawId(m.getExternalId());
        msg.setHasMedia(m.isHasMedia());
        msg.setReceivedAt(m.getReceivedAt() != null ? m.getReceivedAt() : m.getIngestedAt());
        return msg;
    }

    private static String truncate(String s, int max) {
        if (s == null || s.isBlank()) return "";
        return s.length() <= max ? s : s.substring(0, max) + "…";
    }

    private void addAction(BatchRunReport report, String step, String entityType, Long entityId,
                           String summary, String detail) {
        BatchRunReport.BatchActionItem item = new BatchRunReport.BatchActionItem();
        item.setStep(step);
        item.setEntityType(entityType);
        item.setEntityId(entityId);
        item.setSummary(summary);
        item.setDetail(detail);
        item.setStatus(detail != null && detail.equals("failed") ? "FAILED" : "OK");
        report.getActions().add(item);
    }

    private record MessageTarget(Long recordId, String source, IncomingMessage message) {}
}
