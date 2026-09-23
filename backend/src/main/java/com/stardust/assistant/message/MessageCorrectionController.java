package com.stardust.assistant.message;

import com.stardust.assistant.feedback.AiFeedbackService;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/messages")
@RequiredArgsConstructor
public class MessageCorrectionController {

    private final EmailMessageRepository emailRepository;
    private final WhatsAppMessageRepository whatsAppRepository;
    private final AiFeedbackService feedbackService;

    @PatchMapping("/{source}/{id}/labels")
    @Transactional
    public Object correctLabels(
        @PathVariable String source,
        @PathVariable Long id,
        @RequestBody LabelCorrection body
    ) {
        String src = source.trim().toUpperCase();
        if ("EMAIL".equals(src) || "EXCHANGE".equals(src)) {
            EmailMessageRecord m = emailRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
            if (body.getUrgency() != null && !body.getUrgency().equalsIgnoreCase(m.getUrgency())) {
                feedbackService.recordFieldChange("URGENCY_CORRECTION", "MESSAGE", id, "urgency",
                    m.getUrgency(), body.getUrgency(), id, "EMAIL");
                m.setUrgency(body.getUrgency());
            }
            if (body.getSuggestedAction() != null && !body.getSuggestedAction().equalsIgnoreCase(m.getSuggestedAction())) {
                feedbackService.recordFieldChange("ACTION_CORRECTION", "MESSAGE", id, "suggested_action",
                    m.getSuggestedAction(), body.getSuggestedAction(), id, "EMAIL");
                m.setSuggestedAction(body.getSuggestedAction());
            }
            return emailRepository.save(m);
        }
        if ("WA".equals(src) || "WHATSAPP".equals(src)) {
            WhatsAppMessageRecord m = whatsAppRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
            if (body.getUrgency() != null && !body.getUrgency().equalsIgnoreCase(m.getUrgency())) {
                feedbackService.recordFieldChange("URGENCY_CORRECTION", "MESSAGE", id, "urgency",
                    m.getUrgency(), body.getUrgency(), id, "WA");
                m.setUrgency(body.getUrgency());
            }
            if (body.getSuggestedAction() != null && !body.getSuggestedAction().equalsIgnoreCase(m.getSuggestedAction())) {
                feedbackService.recordFieldChange("ACTION_CORRECTION", "MESSAGE", id, "suggested_action",
                    m.getSuggestedAction(), body.getSuggestedAction(), id, "WA");
                m.setSuggestedAction(body.getSuggestedAction());
            }
            return whatsAppRepository.save(m);
        }
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "source must be EMAIL or WA");
    }

    @Data
    public static class LabelCorrection {
        private String urgency;
        private String suggestedAction;
    }
}
