package com.stardust.assistant.message;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.stardust.assistant.ai.AnalysisStatus;
import com.stardust.assistant.ai.FailedAnalysisGuard;
import com.stardust.assistant.contact.Contact;
import com.stardust.assistant.dto.AiAnalysisResult;
import com.stardust.assistant.dto.IncomingMessage;
import com.stardust.assistant.util.PhoneNumberUtils;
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

    /**
     * Update received_at from Exchange/WhatsApp when the message already exists (e.g. after DB import).
     * Returns true if the stored received time was changed.
     */
    @Transactional
    public boolean refreshSenderPhoneIfStored(IncomingMessage message) {
        if (message == null || !"whatsapp".equalsIgnoreCase(message.getSource())) {
            return false;
        }
        if (!PhoneNumberUtils.looksLikeRealPhone(message.getSenderPhone())) {
            return false;
        }
        String externalId = buildExternalId(message);
        return whatsAppRepository.findByExternalId(externalId)
            .map(record -> {
                if (PhoneNumberUtils.looksLikeRealPhone(record.getSenderPhone())) {
                    return false;
                }
                record.setSenderPhone(PhoneNumberUtils.digitsOnly(message.getSenderPhone()));
                whatsAppRepository.save(record);
                log.info("Updated WhatsApp sender phone for {} → {}",
                    externalId, record.getSenderPhone());
                return true;
            })
            .orElse(false);
    }

    @Transactional
    public boolean refreshReceivedAtIfStored(IncomingMessage message) {
        if (message == null || message.getReceivedAt() == null) {
            return false;
        }
        String externalId = buildExternalId(message);
        if ("whatsapp".equalsIgnoreCase(message.getSource())) {
            return whatsAppRepository.findByExternalId(externalId)
                .map(record -> updateReceivedAt(record, message.getReceivedAt()))
                .orElse(false);
        }
        return emailRepository.findByExternalId(externalId)
            .map(record -> updateReceivedAt(record, message.getReceivedAt()))
            .orElse(false);
    }

    private boolean updateReceivedAt(EmailMessageRecord record, LocalDateTime received) {
        if (received.equals(record.getReceivedAt())) {
            return false;
        }
        fillTemporal(record, received, record.getIngestedAt());
        emailRepository.save(record);
        return true;
    }

    private boolean updateReceivedAt(WhatsAppMessageRecord record, LocalDateTime received) {
        if (received.equals(record.getReceivedAt())) {
            return false;
        }
        fillTemporal(record, received, record.getIngestedAt());
        whatsAppRepository.save(record);
        return true;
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
            record.setSenderPhone(PhoneNumberUtils.looksLikeRealPhone(message.getSenderPhone())
                ? PhoneNumberUtils.digitsOnly(message.getSenderPhone())
                : null);
            record.setSenderName(message.getSenderName());
            record.setBodyText(body);
            fillTextMetrics(record, body);
            record.setHasMedia(message.isHasMedia());
            record.setChatId(message.getChatId());
            record.setIsGroup(message.getIsGroup());
            fillTemporal(record, received, now);
            fillContact(record, sender);
            record.setAnalysisStatus(AnalysisStatus.PENDING);
            return whatsAppRepository.save(record).getId();
        }

        EmailMessageRecord record = new EmailMessageRecord();
        record.setExternalId(buildExternalId(message));
        record.setSenderEmail(message.getSenderEmail());
        record.setSenderName(message.getSenderName());
        record.setSubject(message.getSubject());
        record.setFolder(MailFolder.normalize(
            message.getFolder() != null ? message.getFolder() : MailFolder.INBOX));
        record.setDirection(MailDirection.isOutbound(message)
            ? MailDirection.OUTBOUND : MailDirection.INBOUND);
        record.setToEmails(truncateToEmails(message.getToEmails()));
        record.setBodyText(body);
        fillTextMetrics(record, body);
        fillTemporal(record, received, now);
        fillContact(record, sender);
        record.setAnalysisStatus(AnalysisStatus.PENDING);
        return emailRepository.save(record).getId();
    }

    private static String truncateToEmails(String toEmails) {
        if (toEmails == null || toEmails.isBlank()) return null;
        String trimmed = toEmails.trim();
        return trimmed.length() <= 512 ? trimmed : trimmed.substring(0, 512);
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
        copy.setLastError(analysis.getLastError());
        copy.setProjectHint(analysis.getProjectHint());
        copy.setSenderMatchReason(analysis.getSenderMatchReason());
        copy.setSourceSenderName(analysis.getSourceSenderName());
        copy.setSourceSenderIdentifier(analysis.getSourceSenderIdentifier());
        copy.setAiRationale(analysis.getAiRationale());
        copy.setDecisionRationale(analysis.getDecisionRationale());
        return copy;
    }

    private void applyAnalysisFields(EmailMessageRecord record, AiAnalysisResult a, String json) {
        applySharedAnalysisFields(record, a, json);
    }

    private void applyAnalysisFields(WhatsAppMessageRecord record, AiAnalysisResult a, String json) {
        applySharedAnalysisFields(record, a, json);
    }

    private void applySharedAnalysisFields(Object record, AiAnalysisResult a, String json) {
        String priorStatus = getAnalysisStatus(record);
        boolean failed = FailedAnalysisGuard.isFailedAnalysis(a);
        boolean hadGoodAnalysis = AnalysisStatus.ANALYZED.equalsIgnoreCase(priorStatus)
            && getSummary(record) != null
            && !FailedAnalysisGuard.isJunkText(getSummary(record));

        if (failed && hadGoodAnalysis) {
            setAnalysisStatus(record, a.getAnalysisStatus() != null ? a.getAnalysisStatus() : AnalysisStatus.API_ERROR);
            setLastError(record, a.getLastError());
            setModelUsed(record, a.getModelUsed());
            setProcessingLatencyMs(record, a.getProcessingLatencyMs());
            setAnalyzedAt(record, LocalDateTime.now());
            return;
        }

        setUrgency(record, a.getUrgency());
        setSuggestedAction(record, a.getSuggestedAction());
        if (!FailedAnalysisGuard.isJunkText(a.getSummary())) {
            setSummary(record, a.getSummary());
        } else if (getSummary(record) != null && FailedAnalysisGuard.isJunkText(getSummary(record))) {
            setSummary(record, null);
        }
        if (!FailedAnalysisGuard.isJunkText(a.getActionDetail())) {
            setActionDetail(record, a.getActionDetail());
        } else if (getActionDetail(record) != null && FailedAnalysisGuard.isJunkText(getActionDetail(record))) {
            setActionDetail(record, null);
        }
        setDraftReply(record, a.getDraftReply());
        setDelegateContactId(record, a.getDelegateContactId());
        setDelegateName(record, a.getDelegateName());
        setDelegateMessage(record, a.getDelegateMessage());
        setReminderMinutes(record, a.getReminderMinutes());
        setReminderLabel(record, a.getReminderLabel());
        setModelUsed(record, a.getModelUsed());
        setInputTokens(record, a.getInputTokens());
        setOutputTokens(record, a.getOutputTokens());
        setCacheReadTokens(record, a.getCacheReadTokens());
        setEstimatedCostUsd(record, a.getEstimatedCostUsd());
        setProcessingLatencyMs(record, a.getProcessingLatencyMs());
        setAnalysisStatus(record, a.getAnalysisStatus() != null ? a.getAnalysisStatus() : AnalysisStatus.ANALYZED);
        setLastError(record, a.getLastError());
        setProjectHint(record, a.getProjectHint());
        setSenderMatchReason(record, a.getSenderMatchReason());
        setDecisionRationale(record, a.getDecisionRationale());
        setAnalyzedAt(record, LocalDateTime.now());
        setFullAnalysisJson(record, json);
        setRoutingFields(record, a);
    }

    private static void setRoutingFields(Object record, AiAnalysisResult a) {
        if (a.getRoutedTo() != null) setRoutedTo(record, a.getRoutedTo());
        if (a.getMlUrgency() != null) setMlUrgency(record, a.getMlUrgency());
        if (a.getMlAction() != null) setMlAction(record, a.getMlAction());
        if (a.getMlConfidence() != null) setMlConfidence(record, a.getMlConfidence());
        if (a.getMlModelVersion() != null) setMlModelVersion(record, a.getMlModelVersion());
        if (a.getSkipReason() != null) setSkipReason(record, a.getSkipReason());
    }

    private static void setRoutedTo(Object record, String value) {
        if (record instanceof EmailMessageRecord e) e.setRoutedTo(value);
        else if (record instanceof WhatsAppMessageRecord w) w.setRoutedTo(value);
    }

    private static void setMlUrgency(Object record, String value) {
        if (record instanceof EmailMessageRecord e) e.setMlUrgency(value);
        else if (record instanceof WhatsAppMessageRecord w) w.setMlUrgency(value);
    }

    private static void setMlAction(Object record, String value) {
        if (record instanceof EmailMessageRecord e) e.setMlAction(value);
        else if (record instanceof WhatsAppMessageRecord w) w.setMlAction(value);
    }

    private static void setMlConfidence(Object record, java.math.BigDecimal value) {
        if (record instanceof EmailMessageRecord e) e.setMlConfidence(value);
        else if (record instanceof WhatsAppMessageRecord w) w.setMlConfidence(value);
    }

    private static void setMlModelVersion(Object record, String value) {
        if (record instanceof EmailMessageRecord e) e.setMlModelVersion(value);
        else if (record instanceof WhatsAppMessageRecord w) w.setMlModelVersion(value);
    }

    private static void setSkipReason(Object record, String value) {
        if (record instanceof EmailMessageRecord e) e.setSkipReason(value);
        else if (record instanceof WhatsAppMessageRecord w) w.setSkipReason(value);
    }

    private static String getAnalysisStatus(Object record) {
        if (record instanceof EmailMessageRecord e) return e.getAnalysisStatus();
        if (record instanceof WhatsAppMessageRecord w) return w.getAnalysisStatus();
        return null;
    }

    private static String getSummary(Object record) {
        if (record instanceof EmailMessageRecord e) return e.getSummary();
        if (record instanceof WhatsAppMessageRecord w) return w.getSummary();
        return null;
    }

    private static String getActionDetail(Object record) {
        if (record instanceof EmailMessageRecord e) return e.getActionDetail();
        if (record instanceof WhatsAppMessageRecord w) return w.getActionDetail();
        return null;
    }

    private static void setUrgency(Object record, String value) {
        if (record instanceof EmailMessageRecord e) e.setUrgency(value);
        else if (record instanceof WhatsAppMessageRecord w) w.setUrgency(value);
    }

    private static void setSuggestedAction(Object record, String value) {
        if (record instanceof EmailMessageRecord e) e.setSuggestedAction(value);
        else if (record instanceof WhatsAppMessageRecord w) w.setSuggestedAction(value);
    }

    private static void setSummary(Object record, String value) {
        if (record instanceof EmailMessageRecord e) e.setSummary(value);
        else if (record instanceof WhatsAppMessageRecord w) w.setSummary(value);
    }

    private static void setActionDetail(Object record, String value) {
        if (record instanceof EmailMessageRecord e) e.setActionDetail(value);
        else if (record instanceof WhatsAppMessageRecord w) w.setActionDetail(value);
    }

    private static void setDraftReply(Object record, String value) {
        if (record instanceof EmailMessageRecord e) e.setDraftReply(value);
        else if (record instanceof WhatsAppMessageRecord w) w.setDraftReply(value);
    }

    private static void setDelegateContactId(Object record, Long value) {
        if (record instanceof EmailMessageRecord e) e.setDelegateContactId(value);
        else if (record instanceof WhatsAppMessageRecord w) w.setDelegateContactId(value);
    }

    private static void setDelegateName(Object record, String value) {
        if (record instanceof EmailMessageRecord e) e.setDelegateName(value);
        else if (record instanceof WhatsAppMessageRecord w) w.setDelegateName(value);
    }

    private static void setDelegateMessage(Object record, String value) {
        if (record instanceof EmailMessageRecord e) e.setDelegateMessage(value);
        else if (record instanceof WhatsAppMessageRecord w) w.setDelegateMessage(value);
    }

    private static void setReminderMinutes(Object record, int value) {
        if (record instanceof EmailMessageRecord e) e.setReminderMinutes(value);
        else if (record instanceof WhatsAppMessageRecord w) w.setReminderMinutes(value);
    }

    private static void setReminderLabel(Object record, String value) {
        if (record instanceof EmailMessageRecord e) e.setReminderLabel(value);
        else if (record instanceof WhatsAppMessageRecord w) w.setReminderLabel(value);
    }

    private static void setModelUsed(Object record, String value) {
        if (record instanceof EmailMessageRecord e) e.setModelUsed(value);
        else if (record instanceof WhatsAppMessageRecord w) w.setModelUsed(value);
    }

    private static void setInputTokens(Object record, int value) {
        if (record instanceof EmailMessageRecord e) e.setInputTokens(value);
        else if (record instanceof WhatsAppMessageRecord w) w.setInputTokens(value);
    }

    private static void setOutputTokens(Object record, int value) {
        if (record instanceof EmailMessageRecord e) e.setOutputTokens(value);
        else if (record instanceof WhatsAppMessageRecord w) w.setOutputTokens(value);
    }

    private static void setCacheReadTokens(Object record, int value) {
        if (record instanceof EmailMessageRecord e) e.setCacheReadTokens(value);
        else if (record instanceof WhatsAppMessageRecord w) w.setCacheReadTokens(value);
    }

    private static void setEstimatedCostUsd(Object record, java.math.BigDecimal value) {
        if (record instanceof EmailMessageRecord e) e.setEstimatedCostUsd(value);
        else if (record instanceof WhatsAppMessageRecord w) w.setEstimatedCostUsd(value);
    }

    private static void setProcessingLatencyMs(Object record, long value) {
        if (record instanceof EmailMessageRecord e) e.setProcessingLatencyMs(value);
        else if (record instanceof WhatsAppMessageRecord w) w.setProcessingLatencyMs(value);
    }

    private static void setAnalysisStatus(Object record, String value) {
        if (record instanceof EmailMessageRecord e) e.setAnalysisStatus(value);
        else if (record instanceof WhatsAppMessageRecord w) w.setAnalysisStatus(value);
    }

    private static void setLastError(Object record, String value) {
        String stored = value == null || value.length() <= 500 ? value : value.substring(0, 500);
        if (record instanceof EmailMessageRecord e) e.setLastError(stored);
        else if (record instanceof WhatsAppMessageRecord w) w.setLastError(stored);
    }

    private static void setProjectHint(Object record, String value) {
        String stored = value == null || value.length() <= 80 ? value : value.substring(0, 80);
        if (record instanceof EmailMessageRecord e) {
            if (stored != null && !stored.isBlank()) e.setProjectHint(stored);
        } else if (record instanceof WhatsAppMessageRecord w) {
            if (stored != null && !stored.isBlank()) w.setProjectHint(stored);
        }
    }

    private static void setSenderMatchReason(Object record, String value) {
        if (record instanceof EmailMessageRecord e) e.setSenderMatchReason(value);
        else if (record instanceof WhatsAppMessageRecord w) w.setSenderMatchReason(value);
    }

    private static void setDecisionRationale(Object record, String value) {
        if (record instanceof EmailMessageRecord e) e.setDecisionRationale(value);
        else if (record instanceof WhatsAppMessageRecord w) w.setDecisionRationale(value);
    }

    private static void setAnalyzedAt(Object record, LocalDateTime value) {
        if (record instanceof EmailMessageRecord e) e.setAnalyzedAt(value);
        else if (record instanceof WhatsAppMessageRecord w) w.setAnalyzedAt(value);
    }

    private static void setFullAnalysisJson(Object record, String value) {
        if (record instanceof EmailMessageRecord e) e.setFullAnalysisJson(value);
        else if (record instanceof WhatsAppMessageRecord w) w.setFullAnalysisJson(value);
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
