package com.stardust.assistant.message;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.stardust.assistant.contact.Contact;
import com.stardust.assistant.dto.AiAnalysisResult;
import com.stardust.assistant.dto.IncomingMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
@Slf4j
public class MessageStoreService {

    private final EmailMessageRepository emailRepository;
    private final WhatsAppMessageRepository whatsAppRepository;
    private final ObjectMapper objectMapper;

    public boolean alreadyStored(IncomingMessage message) {
        String externalId = buildExternalId(message);
        if ("whatsapp".equalsIgnoreCase(message.getSource())) {
            return whatsAppRepository.existsByExternalId(externalId);
        }
        return emailRepository.existsByExternalId(externalId);
    }

    @Transactional
    public Long saveRawMessage(IncomingMessage message, Contact sender) {
        if (alreadyStored(message)) {
            return null;
        }

        LocalDateTime now = LocalDateTime.now();
        LocalDateTime received = message.getReceivedAt() != null ? message.getReceivedAt() : now;
        String body = message.getContent() != null ? message.getContent() : "";

        if ("whatsapp".equalsIgnoreCase(message.getSource())) {
            WhatsAppMessageRecord record = new WhatsAppMessageRecord();
            record.setExternalId(buildExternalId(message));
            record.setSenderPhone(message.getSenderPhone());
            record.setSenderName(message.getSenderName());
            record.setBodyText(body);
            fillTextMetrics(record, body);
            record.setHasMedia(message.isHasMedia());
            fillTemporal(record, received, now);
            fillContact(record, sender);
            record.setAnalysisStatus("PENDING");
            return whatsAppRepository.save(record).getId();
        }

        EmailMessageRecord record = new EmailMessageRecord();
        record.setExternalId(buildExternalId(message));
        record.setSenderEmail(message.getSenderEmail());
        record.setSenderName(message.getSenderName());
        record.setSubject(message.getSubject());
        record.setBodyText(body);
        fillTextMetrics(record, body);
        fillTemporal(record, received, now);
        fillContact(record, sender);
        record.setAnalysisStatus("PENDING");
        return emailRepository.save(record).getId();
    }

    @Transactional
    public void applyAnalysis(Long recordId, IncomingMessage message, AiAnalysisResult analysis) {
        if (recordId == null) return;

        try {
            AiAnalysisResult snapshot = snapshotForStorage(analysis);
            String json = objectMapper.writeValueAsString(snapshot);

            if ("whatsapp".equalsIgnoreCase(message.getSource())) {
                whatsAppRepository.findById(recordId).ifPresent(record -> {
                    applyAnalysisFields(record, analysis, json);
                    whatsAppRepository.save(record);
                });
            } else {
                emailRepository.findById(recordId).ifPresent(record -> {
                    applyAnalysisFields(record, analysis, json);
                    emailRepository.save(record);
                });
            }
        } catch (Exception e) {
            log.error("Failed to persist analysis for record {}: {}", recordId, e.getMessage());
        }
    }

    private AiAnalysisResult snapshotForStorage(AiAnalysisResult analysis) {
        AiAnalysisResult copy = new AiAnalysisResult();
        copy.setRecordId(analysis.getRecordId());
        copy.setUrgency(analysis.getUrgency());
        copy.setSuggestedAction(analysis.getSuggestedAction());
        copy.setSummary(analysis.getSummary());
        copy.setActionDetail(analysis.getActionDetail());
        copy.setDraftReply(analysis.getDraftReply());
        copy.setReminderMinutes(analysis.getReminderMinutes());
        copy.setReminderLabel(analysis.getReminderLabel());
        copy.setModelUsed(analysis.getModelUsed());
        copy.setDelegateContactId(analysis.getDelegateContactId());
        copy.setDelegateName(analysis.getDelegateName());
        copy.setDelegateMessage(analysis.getDelegateMessage());
        copy.setContactId(analysis.getContactId());
        copy.setSenderPriority(analysis.getSenderPriority());
        copy.setInputTokens(analysis.getInputTokens());
        copy.setOutputTokens(analysis.getOutputTokens());
        copy.setCacheReadTokens(analysis.getCacheReadTokens());
        copy.setEstimatedCostUsd(analysis.getEstimatedCostUsd());
        copy.setProcessingLatencyMs(analysis.getProcessingLatencyMs());
        copy.setAnalysisStatus(analysis.getAnalysisStatus());
        copy.setSenderMatchReason(analysis.getSenderMatchReason());
        copy.setSourceSenderName(analysis.getSourceSenderName());
        copy.setSourceSenderIdentifier(analysis.getSourceSenderIdentifier());
        copy.setAiRationale(analysis.getAiRationale());
        copy.setDecisionRationale(analysis.getDecisionRationale());
        return copy;
    }

    private void applyAnalysisFields(EmailMessageRecord record, AiAnalysisResult a, String json) {
        record.setUrgency(a.getUrgency());
        record.setSuggestedAction(a.getSuggestedAction());
        record.setSummary(a.getSummary());
        record.setActionDetail(a.getActionDetail());
        record.setDraftReply(a.getDraftReply());
        record.setDelegateContactId(a.getDelegateContactId());
        record.setDelegateName(a.getDelegateName());
        record.setDelegateMessage(a.getDelegateMessage());
        record.setReminderMinutes(a.getReminderMinutes());
        record.setReminderLabel(a.getReminderLabel());
        record.setModelUsed(a.getModelUsed());
        record.setInputTokens(a.getInputTokens());
        record.setOutputTokens(a.getOutputTokens());
        record.setCacheReadTokens(a.getCacheReadTokens());
        record.setEstimatedCostUsd(a.getEstimatedCostUsd());
        record.setProcessingLatencyMs(a.getProcessingLatencyMs());
        record.setAnalysisStatus(a.getAnalysisStatus() != null ? a.getAnalysisStatus() : "ANALYZED");
        record.setSenderMatchReason(a.getSenderMatchReason());
        record.setDecisionRationale(a.getDecisionRationale());
        record.setAnalyzedAt(LocalDateTime.now());
        record.setFullAnalysisJson(json);
    }

    private void applyAnalysisFields(WhatsAppMessageRecord record, AiAnalysisResult a, String json) {
        record.setUrgency(a.getUrgency());
        record.setSuggestedAction(a.getSuggestedAction());
        record.setSummary(a.getSummary());
        record.setActionDetail(a.getActionDetail());
        record.setDraftReply(a.getDraftReply());
        record.setDelegateContactId(a.getDelegateContactId());
        record.setDelegateName(a.getDelegateName());
        record.setDelegateMessage(a.getDelegateMessage());
        record.setReminderMinutes(a.getReminderMinutes());
        record.setReminderLabel(a.getReminderLabel());
        record.setModelUsed(a.getModelUsed());
        record.setInputTokens(a.getInputTokens());
        record.setOutputTokens(a.getOutputTokens());
        record.setCacheReadTokens(a.getCacheReadTokens());
        record.setEstimatedCostUsd(a.getEstimatedCostUsd());
        record.setProcessingLatencyMs(a.getProcessingLatencyMs());
        record.setAnalysisStatus(a.getAnalysisStatus() != null ? a.getAnalysisStatus() : "ANALYZED");
        record.setSenderMatchReason(a.getSenderMatchReason());
        record.setDecisionRationale(a.getDecisionRationale());
        record.setAnalyzedAt(LocalDateTime.now());
        record.setFullAnalysisJson(json);
    }

    private void fillTextMetrics(EmailMessageRecord record, String body) {
        record.setBodyLength(body.length());
        record.setWordCount(countWords(body));
    }

    private void fillTextMetrics(WhatsAppMessageRecord record, String body) {
        record.setBodyLength(body.length());
        record.setWordCount(countWords(body));
    }

    private void fillTemporal(EmailMessageRecord record, LocalDateTime received, LocalDateTime ingested) {
        record.setReceivedAt(received);
        record.setIngestedAt(ingested);
        record.setHourOfDay(received.getHour());
        record.setDayOfWeek(received.getDayOfWeek().getValue());
    }

    private void fillTemporal(WhatsAppMessageRecord record, LocalDateTime received, LocalDateTime ingested) {
        record.setReceivedAt(received);
        record.setIngestedAt(ingested);
        record.setHourOfDay(received.getHour());
        record.setDayOfWeek(received.getDayOfWeek().getValue());
    }

    private void fillContact(EmailMessageRecord record, Contact sender) {
        if (sender != null) {
            record.setContactId(sender.getId());
            record.setSenderPriority(sender.getPriority());
        } else {
            record.setSenderPriority(3);
        }
    }

    private void fillContact(WhatsAppMessageRecord record, Contact sender) {
        if (sender != null) {
            record.setContactId(sender.getId());
            record.setSenderPriority(sender.getPriority());
        } else {
            record.setSenderPriority(3);
        }
    }

    private int countWords(String text) {
        if (text == null || text.isBlank()) return 0;
        return text.trim().split("\\s+").length;
    }

    private String buildExternalId(IncomingMessage message) {
        String source = message.getSource() != null ? message.getSource() : "unknown";
        String raw = message.getRawId() != null ? message.getRawId() : String.valueOf(message.hashCode());
        return source + ":" + raw;
    }

    public static BigDecimal estimateCost(String model, int inputTokens, int outputTokens) {
        boolean haiku = model != null && model.contains("haiku");
        double inputRate = haiku ? 0.000001 : 0.000003;
        double outputRate = haiku ? 0.000005 : 0.000015;
        double cost = inputTokens * inputRate + outputTokens * outputRate;
        return BigDecimal.valueOf(cost).setScale(6, RoundingMode.HALF_UP);
    }
}
