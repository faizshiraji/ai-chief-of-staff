package com.stardust.assistant.draft;

import com.stardust.assistant.contact.Contact;
import com.stardust.assistant.contact.ContactRepository;
import com.stardust.assistant.dto.AiAnalysisResult;
import com.stardust.assistant.message.EmailMessageRecord;
import com.stardust.assistant.message.EmailMessageRepository;
import com.stardust.assistant.message.WhatsAppMessageRecord;
import com.stardust.assistant.message.WhatsAppMessageRepository;
import com.stardust.assistant.audit.AuditService;
import com.stardust.assistant.notification.NotificationService;
import com.stardust.assistant.notification.WhatsAppOutboundService;
import com.stardust.assistant.task.Task;
import com.stardust.assistant.task.TaskRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class OutboundDraftService {

    private final OutboundDraftRepository draftRepository;
    private final ContactRepository contactRepository;
    private final DelegationContextService contextService;
    private final WhatsAppOutboundService whatsAppOutboundService;
    private final EmailMessageRepository emailRepository;
    private final WhatsAppMessageRepository whatsAppRepository;
    private final TaskRepository taskRepository;
    private final AuditService auditService;
    private final NotificationService notificationService;

    public List<OutboundDraft> listPending() {
        return draftRepository.findByStatusInOrderByUpdatedAtDesc(
            Arrays.asList(DraftStatus.DRAFT, DraftStatus.READY, DraftStatus.FAILED));
    }

    public OutboundDraft get(Long id) {
        return draftRepository.findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Draft not found"));
    }

    @Transactional
    public OutboundDraft upsertReplyDraft(AiAnalysisResult analysis) {
        if (analysis.getRecordId() == null || analysis.getOriginalMessage() == null) return null;
        String source = normalizeSource(analysis.getOriginalMessage().getSource());
        if (analysis.getDraftReply() == null || analysis.getDraftReply().isBlank()) return null;

        OutboundDraft draft = draftRepository
            .findFirstByMessageRecordIdAndMessageSourceAndDraftTypeAndStatusIn(
                analysis.getRecordId(), source, DraftType.REPLY,
                Arrays.asList(DraftStatus.DRAFT, DraftStatus.READY, DraftStatus.FAILED))
            .orElse(new OutboundDraft());

        populateReplyRecipient(draft, analysis.getRecordId(), source);
        draft.setDraftType(DraftType.REPLY);
        draft.setMessageRecordId(analysis.getRecordId());
        draft.setMessageSource(source);
        draft.setContextBundle(contextService.buildContextBundle(
            analysis.getRecordId(), source, analysis.getContactId()));

        String body = contextService.buildReplyBody(analysis.getDraftReply(), null);
        draft.setBody(body);
        draft.setStatus(DraftStatus.READY);
        if (draft.getSubject() == null && "EMAIL".equals(source)) {
            draft.setSubject("Re: " + loadEmailSubject(analysis.getRecordId()));
        }
        return draftRepository.save(draft);
    }

    @Transactional
    public List<OutboundDraft> createDelegationDrafts(Task task, List<Long> extraContactIds) {
        if (task.getDelegateContactId() == null && (extraContactIds == null || extraContactIds.isEmpty())) {
            return List.of();
        }

        String source = task.getMessageSource();
        String context = contextService.buildContextBundle(
            task.getMessageRecordId(), source, task.getDelegateContactId());

        List<Long> contactIds = new java.util.ArrayList<>();
        if (task.getDelegateContactId() != null) contactIds.add(task.getDelegateContactId());
        if (extraContactIds != null) {
            for (Long id : extraContactIds) {
                if (id != null && !contactIds.contains(id)) contactIds.add(id);
            }
        }

        List<OutboundDraft> created = new java.util.ArrayList<>();
        for (Long contactId : contactIds) {
            Contact delegate = contactRepository.findById(contactId).orElse(null);
            if (delegate == null) continue;

            OutboundDraft draft = new OutboundDraft();
            draft.setDraftType(DraftType.DELEGATION);
            draft.setTaskId(task.getId());
            draft.setMessageRecordId(task.getMessageRecordId());
            draft.setMessageSource(source);
            draft.setRecipientContactId(delegate.getId());
            draft.setRecipientName(delegate.getName());
            draft.setRecipientPhone(delegate.getPhone());
            draft.setRecipientEmail(delegate.getEmail());
            draft.setChannel(resolveChannel(delegate));
            draft.setContextBundle(context);
            draft.setBody(contextService.buildDelegationBody(task, delegate, context));
            draft.setStatus(DraftStatus.READY);
            created.add(draftRepository.save(draft));
        }
        return created;
    }

    @Transactional
    public OutboundDraft updateDraft(Long id, String body, String subject) {
        OutboundDraft draft = get(id);
        if (draft.getStatus() == DraftStatus.SENT) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Draft already sent");
        }
        if (body != null && !body.isBlank()) draft.setBody(body.trim());
        if (subject != null) draft.setSubject(subject.trim());
        draft.setStatus(DraftStatus.READY);
        return draftRepository.save(draft);
    }

    /**
     * Manual send only — never called by schedulers or approve flows.
     */
    @Transactional
    public OutboundDraft sendDraftManual(Long id) {
        OutboundDraft draft = get(id);
        if (draft.getStatus() == DraftStatus.SENT) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Draft already sent");
        }

        if (draft.getChannel() == DraftChannel.EMAIL) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "Email drafts cannot be sent from the server. Copy the draft and send from your mail client.");
        }

        if (draft.getChannel() != DraftChannel.WHATSAPP) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unsupported channel: " + draft.getChannel());
        }

        String phone = draft.getRecipientPhone();
        if (phone == null || phone.isBlank()) {
            draft.setStatus(DraftStatus.FAILED);
            draft.setLastError("Recipient has no phone number");
            return draftRepository.save(draft);
        }

        boolean sent = whatsAppOutboundService.sendMessageManual(phone, draft.getBody());
        draft.setSentAt(LocalDateTime.now());
        draft.setSentBy("manual");
        if (sent) {
            draft.setStatus(DraftStatus.SENT);
            draft.setLastError(null);
            auditService.log("DRAFT_SENT", "user", "DRAFT", id,
                "Manual WhatsApp send", draft.getRecipientName());
            log.info("Manual send: draft #{} → {}", id, draft.getRecipientName());
        } else {
            draft.setStatus(DraftStatus.FAILED);
            draft.setLastError("WhatsApp bridge delivery failed");
            markTaskDeliveryPending(draft);
            auditService.log("DRAFT_FAILED", "DRAFT", id,
                "WhatsApp delivery failed", draft.getRecipientName());
        }
        return draftRepository.save(draft);
    }

    @Transactional
    public OutboundDraft retryFailedDraft(Long id) {
        OutboundDraft draft = get(id);
        if (draft.getStatus() != DraftStatus.FAILED) {
            return draft;
        }
        return sendDraftManual(id);
    }

    private void markTaskDeliveryPending(OutboundDraft draft) {
        if (draft.getTaskId() == null) return;
        taskRepository.findById(draft.getTaskId()).ifPresent(task -> {
            task.setStatus("DELIVERY_PENDING");
            taskRepository.save(task);
            notificationService.sendDeliveryFailureAlert(task.getTitle(), draft.getLastError());
        });
    }

    public List<OutboundDraft> draftsForMessage(Long recordId, String messageSource) {
        return draftRepository.findByMessageRecordIdAndMessageSourceOrderByCreatedAtDesc(
            recordId, normalizeSource(messageSource));
    }

    public List<OutboundDraft> draftsForTask(Long taskId) {
        return draftRepository.findByTaskIdOrderByCreatedAtAsc(taskId);
    }

    public Map<Long, List<OutboundDraft>> draftsForTasks(List<Long> taskIds) {
        if (taskIds == null || taskIds.isEmpty()) {
            return Collections.emptyMap();
        }
        Map<Long, List<OutboundDraft>> grouped = new LinkedHashMap<>();
        for (OutboundDraft draft : draftRepository.findByTaskIdInOrderByTaskIdAscCreatedAtAsc(taskIds)) {
            grouped.computeIfAbsent(draft.getTaskId(), ignored -> new java.util.ArrayList<>()).add(draft);
        }
        return grouped;
    }

    @Transactional
    public OutboundDraft createTaskReplyDraft(Task task, String body, String subject) {
        OutboundDraft draft = new OutboundDraft();
        draft.setDraftType(DraftType.REPLY);
        draft.setTaskId(task.getId());

        if (task.getMessageRecordId() != null && task.getMessageSource() != null) {
            String source = normalizeSource(task.getMessageSource());
            draft.setMessageRecordId(task.getMessageRecordId());
            draft.setMessageSource(source);
            populateReplyRecipient(draft, task.getMessageRecordId(), source);
            draft.setContextBundle(contextService.buildContextBundle(
                task.getMessageRecordId(), source, task.getSourceContactId()));
        } else if (task.getSourceContactId() != null) {
            Contact contact = contactRepository.findById(task.getSourceContactId()).orElse(null);
            if (contact != null) {
                draft.setRecipientContactId(contact.getId());
                draft.setRecipientName(contact.getName());
                draft.setRecipientPhone(contact.getPhone());
                draft.setRecipientEmail(contact.getEmail());
                draft.setChannel(resolveChannel(contact));
            }
        }

        String draftBody = body != null && !body.isBlank()
            ? body
            : (task.getActionDetail() != null && !task.getActionDetail().isBlank()
                ? task.getActionDetail()
                : "Following up on: " + task.getTitle());
        draft.setBody(contextService.buildReplyBody(draftBody, null));
        if (subject != null && !subject.isBlank()) {
            draft.setSubject(subject.trim());
        }
        draft.setStatus(DraftStatus.READY);
        return draftRepository.save(draft);
    }

    @Transactional
    public OutboundDraft saveBriefingDraft(String body) {
        OutboundDraft draft = new OutboundDraft();
        draft.setDraftType(DraftType.BRIEFING);
        draft.setChannel(DraftChannel.INTERNAL);
        draft.setSubject("Morning briefing");
        draft.setBody(body);
        draft.setStatus(DraftStatus.READY);
        return draftRepository.save(draft);
    }

    private void populateReplyRecipient(OutboundDraft draft, Long recordId, String source) {
        if ("WHATSAPP".equals(source)) {
            whatsAppRepository.findById(recordId).ifPresent(m -> {
                draft.setRecipientPhone(m.getSenderPhone());
                draft.setRecipientName(m.getSenderName());
                draft.setChannel(DraftChannel.WHATSAPP);
            });
        } else {
            emailRepository.findById(recordId).ifPresent(m -> {
                draft.setRecipientEmail(m.getSenderEmail());
                draft.setRecipientName(m.getSenderName());
                draft.setChannel(DraftChannel.EMAIL);
                draft.setSubject("Re: " + (m.getSubject() != null ? m.getSubject() : ""));
            });
        }
    }

    private String loadEmailSubject(Long recordId) {
        return emailRepository.findById(recordId).map(EmailMessageRecord::getSubject).orElse("");
    }

    private DraftChannel resolveChannel(Contact c) {
        if (c.getPhone() != null && !c.getPhone().isBlank()) return DraftChannel.WHATSAPP;
        if (c.getEmail() != null && !c.getEmail().isBlank()) return DraftChannel.EMAIL;
        return DraftChannel.INTERNAL;
    }

    private String normalizeSource(String source) {
        if (source == null) return "EMAIL";
        return "whatsapp".equalsIgnoreCase(source) ? "WHATSAPP" : "EMAIL";
    }
}
