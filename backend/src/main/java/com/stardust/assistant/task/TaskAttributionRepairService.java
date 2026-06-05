package com.stardust.assistant.task;

import com.stardust.assistant.ai.AnalysisAttributionService;
import com.stardust.assistant.ai.TaskEligibilityService;
import com.stardust.assistant.contact.Contact;
import com.stardust.assistant.dto.AiAnalysisResult;
import com.stardust.assistant.dto.IncomingMessage;
import com.stardust.assistant.intelligence.SenderIntelligenceService;
import com.stardust.assistant.message.EmailMessageRecord;
import com.stardust.assistant.message.EmailMessageRepository;
import com.stardust.assistant.message.WhatsAppMessageRecord;
import com.stardust.assistant.message.WhatsAppMessageRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class TaskAttributionRepairService {

    private final TaskRepository taskRepository;
    private final EmailMessageRepository emailRepository;
    private final WhatsAppMessageRepository whatsAppRepository;
    private final SenderIntelligenceService senderIntelligenceService;
    private final AnalysisAttributionService analysisAttributionService;
    private final TaskEligibilityService taskEligibilityService;

    @Transactional
    public Map<String, Object> repairAll() {
        int tasksFixed = 0;
        int messagesFixed = 0;

        for (EmailMessageRecord record : emailRepository.findAll()) {
            if (repairMessageRecord(record)) {
                messagesFixed++;
            }
        }
        for (WhatsAppMessageRecord record : whatsAppRepository.findAll()) {
            if (repairWhatsAppRecord(record)) {
                messagesFixed++;
            }
        }

        for (Task task : taskRepository.findAllByOrderByCreatedAtDesc()) {
            if (repairTask(task)) {
                tasksFixed++;
            }
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("tasksFixed", tasksFixed);
        result.put("messagesFixed", messagesFixed);
        return result;
    }

    private boolean repairTask(Task task) {
        IncomingMessage message = loadMessage(task.getMessageRecordId(), task.getMessageSource());
        if (message == null) return false;

        SenderIntelligenceService.SenderResolution resolution = senderIntelligenceService.resolve(message);
        Contact sender = resolution.contact();

        AiAnalysisResult analysis = buildAnalysisFromRecord(task, message, sender, resolution);
        String newTitle = analysisAttributionService.buildTaskTitle(message, sender, analysis);

        task.setTitle(newTitle);
        task.setSourceContactId(sender != null ? sender.getId() : null);
        task.setSourceSenderName(analysis.getSourceSenderName());
        task.setSourceSenderIdentifier(analysis.getSourceSenderIdentifier());
        task.setSenderMatchReason(resolution.matchReason());
        task.setDecisionRationale(analysis.getDecisionRationale());
        taskRepository.save(task);
        return true;
    }

    private boolean repairMessageRecord(EmailMessageRecord record) {
        if (record.getSummary() == null || record.getSummary().isBlank()) return false;

        IncomingMessage message = toEmailIncoming(record);
        SenderIntelligenceService.SenderResolution resolution = senderIntelligenceService.resolve(message);
        Contact sender = resolution.contact();

        AiAnalysisResult analysis = buildAnalysisFromRecord(record, message, sender, resolution);
        record.setSummary(analysis.getSummary());
        record.setContactId(sender != null ? sender.getId() : null);
        record.setSenderPriority(sender != null ? sender.getPriority() : 3);
        record.setSenderMatchReason(resolution.matchReason());
        record.setDecisionRationale(analysis.getDecisionRationale());
        emailRepository.save(record);
        return true;
    }

    private boolean repairWhatsAppRecord(WhatsAppMessageRecord record) {
        if (record.getSummary() == null || record.getSummary().isBlank()) return false;

        IncomingMessage message = toWhatsAppIncoming(record);
        SenderIntelligenceService.SenderResolution resolution = senderIntelligenceService.resolve(message);
        Contact sender = resolution.contact();

        AiAnalysisResult analysis = buildAnalysisFromRecord(record, message, sender, resolution);
        record.setSummary(analysis.getSummary());
        record.setContactId(sender != null ? sender.getId() : null);
        record.setSenderPriority(sender != null ? sender.getPriority() : 3);
        record.setSenderMatchReason(resolution.matchReason());
        record.setDecisionRationale(analysis.getDecisionRationale());
        whatsAppRepository.save(record);
        return true;
    }

    private AiAnalysisResult buildAnalysisFromRecord(Task task, IncomingMessage message, Contact sender,
                                                      SenderIntelligenceService.SenderResolution resolution) {
        AiAnalysisResult analysis = new AiAnalysisResult();
        analysis.setRecordId(task.getMessageRecordId());
        analysis.setActionDetail(task.getActionDetail());
        analysis.setUrgency(task.getUrgency());
        analysis.setSuggestedAction("TASK");
        analysis.setReminderLabel(task.getReminderLabel());
        analysis.setOriginalMessage(message);

        if ("WHATSAPP".equalsIgnoreCase(task.getMessageSource())) {
            whatsAppRepository.findById(task.getMessageRecordId()).ifPresent(r -> {
                analysis.setSummary(r.getSummary());
                analysis.setSuggestedAction(r.getSuggestedAction());
            });
        } else {
            emailRepository.findById(task.getMessageRecordId()).ifPresent(r -> {
                analysis.setSummary(r.getSummary());
                analysis.setSuggestedAction(r.getSuggestedAction());
            });
        }
        if (analysis.getSummary() == null || analysis.getSummary().isBlank()) {
            analysis.setSummary(task.getTitle());
        }

        String reason = taskEligibilityService.explainAutoCreate(analysis, sender);
        analysisAttributionService.apply(message, sender, resolution, analysis, reason);
        return analysis;
    }

    private AiAnalysisResult buildAnalysisFromRecord(EmailMessageRecord record, IncomingMessage message,
                                                      Contact sender,
                                                      SenderIntelligenceService.SenderResolution resolution) {
        AiAnalysisResult analysis = new AiAnalysisResult();
        analysis.setRecordId(record.getId());
        analysis.setSummary(record.getSummary());
        analysis.setActionDetail(record.getActionDetail());
        analysis.setUrgency(record.getUrgency());
        analysis.setSuggestedAction(record.getSuggestedAction());
        analysis.setReminderLabel(record.getReminderLabel());
        analysis.setDelegateContactId(record.getDelegateContactId());
        analysis.setDelegateName(record.getDelegateName());
        analysis.setOriginalMessage(message);
        analysisAttributionService.apply(message, sender, resolution, analysis, null);
        return analysis;
    }

    private AiAnalysisResult buildAnalysisFromRecord(WhatsAppMessageRecord record, IncomingMessage message,
                                                      Contact sender,
                                                      SenderIntelligenceService.SenderResolution resolution) {
        AiAnalysisResult analysis = new AiAnalysisResult();
        analysis.setRecordId(record.getId());
        analysis.setSummary(record.getSummary());
        analysis.setActionDetail(record.getActionDetail());
        analysis.setUrgency(record.getUrgency());
        analysis.setSuggestedAction(record.getSuggestedAction());
        analysis.setReminderLabel(record.getReminderLabel());
        analysis.setDelegateContactId(record.getDelegateContactId());
        analysis.setDelegateName(record.getDelegateName());
        analysis.setOriginalMessage(message);
        analysisAttributionService.apply(message, sender, resolution, analysis, null);
        return analysis;
    }

    private IncomingMessage loadMessage(Long recordId, String source) {
        if (recordId == null || source == null) return null;
        if ("WHATSAPP".equalsIgnoreCase(source)) {
            return whatsAppRepository.findById(recordId).map(r -> toWhatsAppIncoming(r)).orElse(null);
        }
        return emailRepository.findById(recordId).map(r -> toEmailIncoming(r)).orElse(null);
    }

    private static IncomingMessage toEmailIncoming(EmailMessageRecord r) {
        IncomingMessage msg = new IncomingMessage();
        msg.setSource("exchange");
        msg.setSenderEmail(r.getSenderEmail());
        msg.setSenderName(r.getSenderName());
        msg.setSubject(r.getSubject());
        msg.setContent(r.getBodyText());
        msg.setReceivedAt(r.getReceivedAt());
        return msg;
    }

    private static IncomingMessage toWhatsAppIncoming(WhatsAppMessageRecord r) {
        IncomingMessage msg = new IncomingMessage();
        msg.setSource("whatsapp");
        msg.setSenderPhone(r.getSenderPhone());
        msg.setSenderName(r.getSenderName());
        msg.setContent(r.getBodyText());
        msg.setHasMedia(r.isHasMedia());
        msg.setReceivedAt(r.getReceivedAt());
        return msg;
    }
}
