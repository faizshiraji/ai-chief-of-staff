package com.stardust.assistant.draft;

import com.stardust.assistant.dto.AiAnalysisResult;
import com.stardust.assistant.dto.IncomingMessage;
import com.stardust.assistant.message.EmailMessageRecord;
import com.stardust.assistant.message.EmailMessageRepository;
import com.stardust.assistant.message.WhatsAppMessageRecord;
import com.stardust.assistant.message.WhatsAppMessageRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class OnDemandDraftService {

    private final EmailMessageRepository emailRepository;
    private final WhatsAppMessageRepository whatsAppRepository;
    private final OutboundDraftService outboundDraftService;

    @Transactional
    public OutboundDraft generate(String source, Long recordId) {
        if (source == null || recordId == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "source and id required");
        }
        String src = source.trim().toUpperCase();
        AiAnalysisResult analysis = new AiAnalysisResult();
        analysis.setRecordId(recordId);
        IncomingMessage original = new IncomingMessage();

        if ("EMAIL".equals(src) || "EXCHANGE".equals(src)) {
            EmailMessageRecord m = emailRepository.findById(recordId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "email not found"));
            if (m.getDraftReply() != null && !m.getDraftReply().isBlank()) {
                analysis.setDraftReply(m.getDraftReply());
            } else {
                String draft = buildTemplate(m.getSenderName(), m.getSubject(), m.getBodyText(), m.getSummary());
                analysis.setDraftReply(draft);
                m.setDraftReply(draft);
                emailRepository.save(m);
            }
            analysis.setContactId(m.getContactId());
            original.setSource("exchange");
            original.setSenderEmail(m.getSenderEmail());
            original.setSenderName(m.getSenderName());
            original.setSubject(m.getSubject());
            original.setContent(m.getBodyText());
        } else if ("WA".equals(src) || "WHATSAPP".equals(src)) {
            WhatsAppMessageRecord m = whatsAppRepository.findById(recordId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "whatsapp not found"));
            if (m.getDraftReply() != null && !m.getDraftReply().isBlank()) {
                analysis.setDraftReply(m.getDraftReply());
            } else {
                String draft = buildTemplate(m.getSenderName(), null, m.getBodyText(), m.getSummary());
                analysis.setDraftReply(draft);
                m.setDraftReply(draft);
                whatsAppRepository.save(m);
            }
            analysis.setContactId(m.getContactId());
            original.setSource("whatsapp");
            original.setSenderPhone(m.getSenderPhone());
            original.setSenderName(m.getSenderName());
            original.setContent(m.getBodyText());
        } else {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "source must be EMAIL or WA");
        }

        analysis.setOriginalMessage(original);
        OutboundDraft draft = outboundDraftService.upsertReplyDraft(analysis);
        if (draft == null) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to create draft");
        }
        return draft;
    }

    static String buildTemplate(String senderName, String subject, String body, String summary) {
        String who = senderName != null && !senderName.isBlank() ? senderName : "there";
        String gist = summary != null && !summary.isBlank() ? summary.trim()
            : (body != null ? body.trim() : "");
        if (gist.length() > 280) gist = gist.substring(0, 280) + "…";
        StringBuilder sb = new StringBuilder();
        sb.append("Hi ").append(who).append(",\n\n");
        sb.append("Thanks for your message");
        if (subject != null && !subject.isBlank()) {
            sb.append(" regarding \"").append(subject.trim()).append("\"");
        }
        sb.append(".\n\n");
        if (!gist.isBlank()) {
            sb.append("Regarding: ").append(gist).append("\n\n");
        }
        sb.append("I will review and get back to you shortly.\n\nBest regards");
        return sb.toString();
    }
}
