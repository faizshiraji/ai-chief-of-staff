package com.stardust.assistant.reliability;

import com.stardust.assistant.audit.AuditService;
import com.stardust.assistant.draft.DraftStatus;
import com.stardust.assistant.draft.OutboundDraft;
import com.stardust.assistant.draft.OutboundDraftRepository;
import com.stardust.assistant.draft.OutboundDraftService;
import com.stardust.assistant.notification.WhatsAppOutboundService;
import com.stardust.assistant.settings.reliability.ReliabilitySettingsService;
import com.stardust.assistant.task.Task;
import com.stardust.assistant.task.TaskRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Component
@RequiredArgsConstructor
@Slf4j
public class DeliveryRetryScheduler {

    private final OutboundDraftRepository draftRepository;
    private final OutboundDraftService outboundDraftService;
    private final TaskRepository taskRepository;
    private final WhatsAppOutboundService whatsAppOutboundService;
    private final ReliabilitySettingsService reliabilitySettingsService;
    private final AuditService auditService;

    @Scheduled(fixedDelayString = "${app.delivery.retry.interval-ms:300000}")
    @Transactional
    public void retryFailedDeliveries() {
        if (!reliabilitySettingsService.getOrCreate().isWhatsappRetryEnabled()) return;
        if (!whatsAppOutboundService.isBridgeReachable()) {
            log.debug("WhatsApp bridge unreachable — skipping delivery retry");
            return;
        }

        List<OutboundDraft> failed = draftRepository.findByStatusOrderByUpdatedAtDesc(DraftStatus.FAILED);
        for (OutboundDraft draft : failed) {
            if (draft.getTaskId() == null) continue;
            Task task = taskRepository.findById(draft.getTaskId()).orElse(null);
            if (task == null || !"DELIVERY_PENDING".equals(task.getStatus())) continue;

            log.info("Retrying failed draft #{} for task #{}", draft.getId(), task.getId());
            auditService.log("DELIVERY_RETRY", "TASK", task.getId(),
                "Retrying WhatsApp draft #" + draft.getId());
            outboundDraftService.retryFailedDraft(draft.getId());
        }
    }
}
