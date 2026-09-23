package com.stardust.assistant.task;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.stardust.assistant.message.EmailMessageRepository;
import com.stardust.assistant.message.WhatsAppMessageRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class TaskEnrichmentService {

    private final EmailMessageRepository emailRepository;
    private final WhatsAppMessageRepository whatsAppRepository;
    private final ObjectMapper objectMapper;

    public void enrich(List<Task> tasks) {
        if (tasks == null || tasks.isEmpty()) {
            return;
        }
        for (Task task : tasks) {
            enrichOne(task);
        }
    }

    private void enrichOne(Task task) {
        if (task.getMessageRecordId() == null || task.getMessageSource() == null) {
            fillFromDecisionRationale(task);
            fillBnFallbacks(task);
            return;
        }

        if ("WHATSAPP".equalsIgnoreCase(task.getMessageSource())) {
            whatsAppRepository.findById(task.getMessageRecordId()).ifPresent(record -> {
                copyIfBlank(task::getSummary, task::setSummary, record.getSummary());
                copyIfBlank(task::getSuggestedAction, task::setSuggestedAction, record.getSuggestedAction());
                if (record.getReceivedAt() != null) {
                    task.setSourceReceivedAt(record.getReceivedAt());
                }
                copyIfBlank(task::getSummaryBn, task::setSummaryBn, record.getSummary());
                copyIfBlank(task::getActionDetailBn, task::setActionDetailBn, record.getActionDetail());
            });
        } else {
            emailRepository.findById(task.getMessageRecordId()).ifPresent(record -> {
                copyIfBlank(task::getSummary, task::setSummary, record.getSummary());
                copyIfBlank(task::getSuggestedAction, task::setSuggestedAction, record.getSuggestedAction());
                if (record.getReceivedAt() != null) {
                    task.setSourceReceivedAt(record.getReceivedAt());
                }
                copyIfBlank(task::getSummaryBn, task::setSummaryBn, record.getSummary());
                copyIfBlank(task::getActionDetailBn, task::setActionDetailBn, record.getActionDetail());
            });
        }

        fillFromDecisionRationale(task);
        fillBnFallbacks(task);
    }

    private void fillFromDecisionRationale(Task task) {
        if (task.getSuggestedAction() != null && !task.getSuggestedAction().isBlank()) {
            return;
        }
        if (task.getDecisionRationale() == null || task.getDecisionRationale().isBlank()) {
            return;
        }
        try {
            JsonNode root = objectMapper.readTree(task.getDecisionRationale());
            String action = root.path("decision").path("suggestedAction").asText(null);
            if (action != null && !action.isBlank()) {
                task.setSuggestedAction(action);
            }
        } catch (Exception ignored) {
            // keep existing value
        }
    }

    private void fillBnFallbacks(Task task) {
        if (isBlank(task.getSummaryBn())) {
            task.setSummaryBn(firstNonBlank(task.getSummary(), task.getTitle()));
        }
        if (isBlank(task.getActionDetailBn())) {
            task.setActionDetailBn(task.getActionDetail());
        }
        if (task.getSourceReceivedAt() == null) {
            task.setSourceReceivedAt(task.getCreatedAt());
        }
    }

    private static <T> void copyIfBlank(java.util.function.Supplier<T> getter,
                                        java.util.function.Consumer<T> setter, T value) {
        T current = getter.get();
        if (current == null || (current instanceof String s && s.isBlank())) {
            if (value != null && (!(value instanceof String str) || !str.isBlank())) {
                setter.accept(value);
            }
        }
    }

    private static String firstNonBlank(String preferred, String fallback) {
        if (preferred != null && !preferred.isBlank()) return preferred;
        if (fallback != null && !fallback.isBlank()) return fallback;
        return null;
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
