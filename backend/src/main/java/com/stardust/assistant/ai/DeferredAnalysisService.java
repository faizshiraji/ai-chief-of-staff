package com.stardust.assistant.ai;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.stardust.assistant.contact.Contact;
import com.stardust.assistant.draft.OutboundDraftService;
import com.stardust.assistant.intelligence.SenderIntelligenceService;
import com.stardust.assistant.dto.AiAnalysisResult;
import com.stardust.assistant.dto.IncomingMessage;
import com.stardust.assistant.message.MessageStoreService;
import com.stardust.assistant.audit.AuditService;
import com.stardust.assistant.notification.NotificationService;
import com.stardust.assistant.routing.AnalysisRoutingService;
import com.stardust.assistant.settings.claude.ClaudeRuntimeConfig;
import com.stardust.assistant.settings.claude.ClaudeSettingsService;
import com.stardust.assistant.settings.cost.CostSettingsService;
import com.stardust.assistant.settings.reliability.ReliabilitySettingsService;
import com.stardust.assistant.task.TaskService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class DeferredAnalysisService {

    private final DeferredAnalysisRepository repository;
    private final ObjectMapper objectMapper;
    private final ClaudeService claudeService;
    private final AnalysisRoutingService analysisRoutingService;
    private final MessageStoreService messageStore;
    private final NotificationService notificationService;
    private final TaskService taskService;
    private final TaskEligibilityService taskEligibilityService;
    private final SenderIntelligenceService senderIntelligenceService;
    private final SimpMessagingTemplate websocket;
    private final OutboundDraftService outboundDraftService;
    private final CostSettingsService costSettingsService;
    private final AuditService auditService;
    private final AnalysisAttributionService analysisAttributionService;
    private final ReliabilitySettingsService reliabilitySettingsService;
    private final ClaudeSettingsService claudeSettingsService;

    @Value("${claude.batch.enabled:true}")
    private boolean batchEnabled;

    @Value("${claude.batch.defer-priority-min:3}")
    private int deferPriorityMin;

    public boolean shouldDefer(IncomingMessage message, Contact sender) {
        int priority = sender != null ? sender.getPriority() : 3;
        return shouldDefer(message, sender, priority);
    }

    public boolean shouldDefer(IncomingMessage message, Contact sender, int effectivePriority) {
        if (!batchEnabled) return false;
        if ("whatsapp".equalsIgnoreCase(message.getSource())) return false;
        if (costSettingsService.isRealtimeStarredOverrideEnabled()
            && sender != null && sender.isStarred()) {
            return false;
        }
        return effectivePriority >= deferPriorityMin;
    }

    @Transactional
    public void enqueue(Long recordId, IncomingMessage message) {
        try {
            String source = "whatsapp".equalsIgnoreCase(message.getSource()) ? "WHATSAPP" : "EMAIL";
            String payloadJson = objectMapper.writeValueAsString(message);
            DeferredAnalysis record = DeferredAnalysisUpsert.prepare(
                repository.findByMessageRecordIdAndMessageSource(recordId, source),
                recordId,
                source,
                payloadJson,
                LocalDateTime.now()
            );
            repository.save(record);

            AiAnalysisResult pending = new AiAnalysisResult();
            pending.setAnalysisStatus(AnalysisStatus.PENDING_DEFERRED);
            pending.setSummary("Queued for batch analysis");
            pending.setUrgency("LOW");
            pending.setSuggestedAction("TASK");
            messageStore.applyAnalysis(recordId, message, pending);
            log.info("Deferred analysis upserted for {} record #{} (id={})",
                source, recordId, record.getId());
        } catch (Exception e) {
            log.error("Failed to enqueue deferred analysis: {}", e.getMessage());
        }
    }

    @Scheduled(cron = "${claude.batch.cron:0 0 2 * * *}")
    public void processBatch() {
        if (!batchEnabled) return;

        if (reliabilitySettingsService.isPauseAi()) {
            log.info("Deferred batch skipped — AI paused (kill switch)");
            return;
        }
        ClaudeRuntimeConfig cfg = claudeSettingsService.getRuntimeConfig();
        if (!cfg.isConfigured() || !cfg.isEnabled()) {
            log.info("Deferred batch skipped — Claude disabled or not configured");
            return;
        }

        List<DeferredAnalysis> queued = repository.findByStatusOrderByCreatedAtAsc("QUEUED");
        if (queued.isEmpty()) return;

        log.info("Processing {} deferred analyses", queued.size());
        String batchId = "batch-" + System.currentTimeMillis();

        for (DeferredAnalysis item : queued) {
            processOne(item, batchId);
        }
    }

    @Transactional
    public void processOnePublic(DeferredAnalysis item, String batchId) {
        processOne(item, batchId);
    }

    @Transactional
    protected void processOne(DeferredAnalysis item, String batchId) {
        try {
            IncomingMessage message = objectMapper.readValue(item.getPayloadJson(), IncomingMessage.class);
            SenderIntelligenceService.SenderResolution resolution = senderIntelligenceService.resolve(message);
            Contact sender = resolution.contact();
            if (claudeService.shouldDeferForCostLimit()) {
                log.info("Batch item #{} skipped — cost limit defer", item.getId());
                return;
            }

            AiAnalysisResult analysis = analysisRoutingService.analyze(
                message, item.getMessageRecordId(), message.getSource(), sender, resolution.effectivePriority());
            analysis.setRecordId(item.getMessageRecordId());
            analysis.setOriginalMessage(message);
            String taskReason = taskEligibilityService.shouldAutoCreateTask(analysis, sender)
                ? taskEligibilityService.explainAutoCreate(analysis, sender) : null;
            analysisAttributionService.apply(message, sender, resolution, analysis, taskReason);
            messageStore.applyAnalysis(item.getMessageRecordId(), message, analysis);
            outboundDraftService.upsertReplyDraft(analysis);
            websocket.convertAndSend("/topic/new-analysis", analysis);

            if ("HIGH".equals(analysis.getUrgency())) {
                notificationService.sendEmergencyAlert(
                    message.getSenderName(),
                    analysis.getSummary(),
                    analysis.getReminderLabel()
                );
            }
            if (taskReason != null) {
                taskService.createPendingTask(analysis, message, sender, resolution, taskReason);
            }

            auditService.log("BATCH_PROCESSED", "MESSAGE", item.getMessageRecordId(),
                "Deferred batch analyzed", analysis.getUrgency());

            item.setStatus("PROCESSED");
            item.setBatchId(batchId);
            item.setProcessedAt(LocalDateTime.now());
            repository.save(item);
        } catch (Exception e) {
            log.error("Deferred analysis failed for #{}: {}", item.getId(), e.getMessage());
            item.setStatus("FAILED");
            repository.save(item);
        }
    }

    public Map<String, Object> queueStats() {
        List<DeferredAnalysis> all = repository.findAll();
        long queued = all.stream().filter(r -> "QUEUED".equals(r.getStatus())).count();
        long processed = all.stream().filter(r -> "PROCESSED".equals(r.getStatus())).count();
        Map<String, Object> stats = new HashMap<>();
        stats.put("queued", queued);
        stats.put("processed", processed);
        stats.put("total", all.size());
        return stats;
    }
}
