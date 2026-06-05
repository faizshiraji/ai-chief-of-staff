package com.stardust.assistant.connector;

import com.stardust.assistant.ai.ClaudeService;
import com.stardust.assistant.ai.ContentExtractService;
import com.stardust.assistant.ai.DeferredAnalysisService;
import com.stardust.assistant.ai.TaskEligibilityService;
import com.stardust.assistant.ai.AnalysisAttributionService;
import com.stardust.assistant.audit.AuditService;
import com.stardust.assistant.contact.Contact;
import com.stardust.assistant.dto.AiAnalysisResult;
import com.stardust.assistant.dto.IncomingMessage;
import com.stardust.assistant.draft.OutboundDraftService;
import com.stardust.assistant.intelligence.SenderIntelligenceService;
import com.stardust.assistant.message.MessageStoreService;
import com.stardust.assistant.notification.NotificationService;
import com.stardust.assistant.settings.reliability.ReliabilitySettingsService;
import com.stardust.assistant.task.Task;
import com.stardust.assistant.task.TaskService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@Slf4j
public class MessageProcessor {

    private final ClaudeService claudeService;
    private final SenderIntelligenceService senderIntelligenceService;
    private final MessageStoreService messageStore;
    private final TaskService taskService;
    private final NotificationService notificationService;
    private final DeferredAnalysisService deferredAnalysisService;
    private final TaskEligibilityService taskEligibilityService;
    private final SimpMessagingTemplate websocket;
    private final OutboundDraftService outboundDraftService;
    private final ContentExtractService contentExtractService;
    private final AuditService auditService;
    private final ReliabilitySettingsService reliabilitySettingsService;
    private final AnalysisAttributionService analysisAttributionService;

    public void processAndAnalyze(IncomingMessage message) {
        if (messageStore.alreadyStored(message)) {
            log.debug("Message already stored, skipping: {}", message.getRawId());
            return;
        }

        SenderIntelligenceService.SenderResolution resolution = senderIntelligenceService.resolve(message);
        Contact sender = resolution.contact();

        log.info("Processing {} message from {} ({})",
            message.getSource(),
            message.getSenderEmail() != null ? message.getSenderEmail() : message.getSenderPhone(),
            resolution.matchReason());

        Long recordId = messageStore.saveRawMessage(message, sender);
        if (recordId == null) return;

        auditService.log("MESSAGE_INGESTED", "MESSAGE", recordId,
            message.getSource() + " from " + senderLabel(message));

        IncomingMessage forAnalysis = prepareMessage(message);

        if (claudeService.shouldDeferForCostLimit()) {
            deferredAnalysisService.enqueue(recordId, forAnalysis);
            auditService.log("MESSAGE_DEFERRED", "MESSAGE", recordId, "Deferred — cost limit");
            log.info("Email deferred for cost limit → id:{}", recordId);
            return;
        }

        if (deferredAnalysisService.shouldDefer(forAnalysis, sender, resolution.effectivePriority())) {
            deferredAnalysisService.enqueue(recordId, forAnalysis);
            auditService.log("MESSAGE_DEFERRED", "MESSAGE", recordId, "Deferred — batch queue");
            log.info("Email deferred for batch analysis → id:{}", recordId);
            return;
        }

        AiAnalysisResult analysis = claudeService.analyzeMessage(forAnalysis, recordId, message.getSource());
        analysis.setOriginalMessage(message);
        enrichAnalysis(message, sender, resolution, analysis);

        if (shouldRequeueOnFailure(analysis)) {
            deferredAnalysisService.enqueue(recordId, forAnalysis);
            auditService.log("MESSAGE_QUEUED", "MESSAGE", recordId, "Queued — API failure retry");
            log.info("Re-queued message #{} after API failure", recordId);
            return;
        }

        finalizeAnalysis(recordId, message, analysis, sender, resolution);
    }

    public AiAnalysisResult reanalyzeExisting(Long recordId, IncomingMessage original,
                                               IncomingMessage prepared, Contact sender) {
        SenderIntelligenceService.SenderResolution resolution = senderIntelligenceService.resolve(original);
        if (sender == null) {
            sender = resolution.contact();
        }
        AiAnalysisResult analysis = claudeService.analyzeMessage(
            prepared, recordId, normalizeSource(original.getSource()));
        if (shouldRequeueOnFailure(analysis)) {
            deferredAnalysisService.enqueue(recordId, prepared);
            auditService.log("MESSAGE_QUEUED", "MESSAGE", recordId, "Re-queued after API failure");
            return analysis;
        }
        analysis.setOriginalMessage(original);
        enrichAnalysis(original, sender, resolution, analysis);
        finalizeAnalysis(recordId, original, analysis, sender, resolution);
        return analysis;
    }

    public void finalizeAnalysis(Long recordId, IncomingMessage message, AiAnalysisResult analysis,
                                 Contact sender, SenderIntelligenceService.SenderResolution resolution) {
        analysis.setRecordId(recordId);
        analysis.setOriginalMessage(message);

        messageStore.applyAnalysis(recordId, message, analysis);
        outboundDraftService.upsertReplyDraft(analysis);
        websocket.convertAndSend("/topic/new-analysis", analysis);

        if ("HIGH".equals(analysis.getUrgency())) {
            notificationService.sendEmergencyAlert(
                message.getSenderName(),
                analysis.getSummary(),
                analysis.getReminderLabel()
            );
        }

        if (taskEligibilityService.shouldAutoCreateTask(analysis, sender)) {
            String reason = taskEligibilityService.explainAutoCreate(analysis, sender);
            Task task = taskService.createPendingTask(analysis, message, sender, resolution, reason);
            if (task != null) {
                auditService.log("TASK_CREATED", "TASK", task.getId(),
                    "Auto-created from message", task.getTitle());
            }
        }

        log.info("Stored & analyzed → id:{} urgency:{} model:{} tokens:{}",
            recordId, analysis.getUrgency(), analysis.getModelUsed(), analysis.getInputTokens());
    }

    private void enrichAnalysis(IncomingMessage message, Contact sender,
                                SenderIntelligenceService.SenderResolution resolution,
                                AiAnalysisResult analysis) {
        String taskReason = taskEligibilityService.shouldAutoCreateTask(analysis, sender)
            ? taskEligibilityService.explainAutoCreate(analysis, sender) : null;
        analysisAttributionService.apply(message, sender, resolution, analysis, taskReason);
    }

    private static String normalizeSource(String source) {
        if (source == null) return "EMAIL";
        return "whatsapp".equalsIgnoreCase(source) ? "WHATSAPP" : "EMAIL";
    }

    private IncomingMessage prepareMessage(IncomingMessage message) {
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

    private boolean shouldRequeueOnFailure(AiAnalysisResult analysis) {
        if (!reliabilitySettingsService.isQueueOnApiFailure()) return false;
        String status = analysis.getAnalysisStatus();
        return "API_ERROR".equals(status)
            || (status != null && status.startsWith("API_ERROR_"));
    }

    private static String senderLabel(IncomingMessage message) {
        if (message.getSenderName() != null && !message.getSenderName().isBlank()) {
            return message.getSenderName();
        }
        if (message.getSenderEmail() != null) return message.getSenderEmail();
        return message.getSenderPhone() != null ? message.getSenderPhone() : "unknown";
    }
}
