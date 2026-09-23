package com.stardust.assistant.routing;

import com.stardust.assistant.ai.AnalysisStatus;
import com.stardust.assistant.ai.ContentExtractService;
import com.stardust.assistant.connector.MessageProcessor;
import com.stardust.assistant.contact.Contact;
import com.stardust.assistant.dto.AiAnalysisResult;
import com.stardust.assistant.dto.IncomingMessage;
import com.stardust.assistant.feedback.AiFeedbackService;
import com.stardust.assistant.intelligence.SenderIntelligenceService;
import com.stardust.assistant.message.EmailMessageRecord;
import com.stardust.assistant.message.EmailMessageRepository;
import com.stardust.assistant.message.WhatsAppMessageRecord;
import com.stardust.assistant.message.WhatsAppMessageRepository;
import org.springframework.context.annotation.Lazy;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ForceAnalyzeService {

    private final EmailMessageRepository emailRepository;
    private final WhatsAppMessageRepository whatsAppRepository;
    private final MessageProcessor messageProcessor;
    private final ContentExtractService contentExtractService;
    private final SenderIntelligenceService senderIntelligenceService;
    private final AiFeedbackService feedbackService;

    public ForceAnalyzeService(
        EmailMessageRepository emailRepository,
        WhatsAppMessageRepository whatsAppRepository,
        @Lazy MessageProcessor messageProcessor,
        ContentExtractService contentExtractService,
        SenderIntelligenceService senderIntelligenceService,
        AiFeedbackService feedbackService
    ) {
        this.emailRepository = emailRepository;
        this.whatsAppRepository = whatsAppRepository;
        this.messageProcessor = messageProcessor;
        this.contentExtractService = contentExtractService;
        this.senderIntelligenceService = senderIntelligenceService;
        this.feedbackService = feedbackService;
    }

    public AiAnalysisResult forceAnalyze(String source, Long recordId) {
        if (source == null || recordId == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "source and id required");
        }
        String src = source.trim().toUpperCase();
        IncomingMessage raw;
        String oldRouted = null;
        if ("EMAIL".equals(src) || "EXCHANGE".equals(src)) {
            EmailMessageRecord m = emailRepository.findById(recordId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "email not found"));
            oldRouted = m.getRoutedTo();
            raw = toIncoming(m);
            m.setSkipReason(null);
            m.setRoutedTo(null);
            emailRepository.save(m);
            src = "EMAIL";
        } else if ("WA".equals(src) || "WHATSAPP".equals(src)) {
            WhatsAppMessageRecord m = whatsAppRepository.findById(recordId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "whatsapp not found"));
            oldRouted = m.getRoutedTo();
            raw = toIncoming(m);
            m.setSkipReason(null);
            m.setRoutedTo(null);
            whatsAppRepository.save(m);
            src = "WA";
        } else {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "source must be EMAIL or WA");
        }

        if (RoutedTo.RULE_SKIP.equals(oldRouted)) {
            feedbackService.recordFieldChange(
                "FORCE_ANALYZE", "MESSAGE", recordId, "routed_to",
                RoutedTo.RULE_SKIP, "LLM", recordId, src);
        }

        IncomingMessage prepared = prepare(raw);
        Contact sender = senderIntelligenceService.resolve(raw).contact();
        AiAnalysisResult result = messageProcessor.reanalyzeExisting(recordId, raw, prepared, sender);
        if (result.getAnalysisStatus() == null) {
            result.setAnalysisStatus(AnalysisStatus.ANALYZED);
        }
        return result;
    }

    private IncomingMessage prepare(IncomingMessage message) {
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
}
