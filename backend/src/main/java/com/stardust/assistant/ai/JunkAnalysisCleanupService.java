package com.stardust.assistant.ai;

import com.stardust.assistant.audit.AuditService;
import com.stardust.assistant.message.EmailMessageRepository;
import com.stardust.assistant.message.WhatsAppMessageRepository;
import com.stardust.assistant.task.Task;
import com.stardust.assistant.task.TaskRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class JunkAnalysisCleanupService {

    private final TaskRepository taskRepository;
    private final EmailMessageRepository emailRepository;
    private final WhatsAppMessageRepository whatsAppRepository;
    private final AuditService auditService;

    @Transactional
    public Map<String, Object> cleanupAll() {
        int tasksDismissed = dismissJunkTasks();
        int tasksSummariesCleared = clearJunkTaskFields();
        int emailsCleared = emailRepository.clearJunkSummaries();
        int whatsAppCleared = whatsAppRepository.clearJunkSummaries();

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("tasksDismissed", tasksDismissed);
        result.put("taskSummariesCleared", tasksSummariesCleared);
        result.put("emailSummariesCleared", emailsCleared);
        result.put("whatsappSummariesCleared", whatsAppCleared);
        result.put("dismissed", tasksDismissed);
        log.info("Junk analysis cleanup: {} tasks dismissed, {} task summaries cleared, {} emails, {} WhatsApp",
            tasksDismissed, tasksSummariesCleared, emailsCleared, whatsAppCleared);
        auditService.log("JUNK_CLEANUP", "SYSTEM", 1L,
            "Cleared junk API error data",
            result.toString());
        return result;
    }

    private int dismissJunkTasks() {
        List<Task> junk = taskRepository.findJunkApiErrorTasks();
        List<Long> dismissedIds = new ArrayList<>();
        for (Task task : junk) {
            if ("DISMISSED".equals(task.getStatus()) || "COMPLETED".equals(task.getStatus())) {
                continue;
            }
            task.setStatus("DISMISSED");
            taskRepository.save(task);
            dismissedIds.add(task.getId());
        }
        return dismissedIds.size();
    }

    private int clearJunkTaskFields() {
        int cleared = 0;
        for (Task task : taskRepository.findTasksWithJunkSummaries()) {
            boolean changed = false;
            if (FailedAnalysisGuard.isJunkText(task.getSummary())) {
                task.setSummary(null);
                changed = true;
            }
            if (FailedAnalysisGuard.isJunkText(task.getSummaryBn())) {
                task.setSummaryBn(null);
                changed = true;
            }
            if (FailedAnalysisGuard.isJunkText(task.getActionDetail())) {
                task.setActionDetail(null);
                changed = true;
            }
            if (FailedAnalysisGuard.isJunkText(task.getActionDetailBn())) {
                task.setActionDetailBn(null);
                changed = true;
            }
            if (FailedAnalysisGuard.isJunkText(task.getTitle())
                && !"DISMISSED".equals(task.getStatus())
                && !"COMPLETED".equals(task.getStatus())) {
                task.setStatus("DISMISSED");
                changed = true;
            }
            if (changed) {
                taskRepository.save(task);
                cleared++;
            }
        }
        return cleared;
    }
}
