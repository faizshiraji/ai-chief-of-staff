package com.stardust.assistant.memory;

import com.stardust.assistant.cache.AppCacheService;
import com.stardust.assistant.contact.Contact;
import com.stardust.assistant.dto.AiAnalysisResult;
import com.stardust.assistant.dto.IncomingMessage;
import com.stardust.assistant.message.EmailMessageRecord;
import com.stardust.assistant.message.EmailMessageRepository;
import com.stardust.assistant.message.WhatsAppMessageRecord;
import com.stardust.assistant.message.WhatsAppMessageRepository;
import com.stardust.assistant.note.Note;
import com.stardust.assistant.note.NoteRepository;
import com.stardust.assistant.task.Task;
import com.stardust.assistant.task.TaskRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ContactMemoryService {

    private static final Pattern ACTION_KEYWORDS = Pattern.compile(
        "(?i)\\b(follow[ -]?up|action|deadline|must|urgent|pending|waiting|approve|remind)\\b"
    );

    private final ContactMemoryRepository memoryRepository;
    private final NoteRepository noteRepository;
    private final TaskRepository taskRepository;
    private final EmailMessageRepository emailMessageRepository;
    private final WhatsAppMessageRepository whatsAppMessageRepository;
    private final AppCacheService cache;

    @Value("${app.memory.refresh.llm-brief.enabled:false}")
    private boolean llmBriefEnabled;

    public ContactMemory getOrCreate(Long contactId) {
        return memoryRepository.findByContactId(contactId)
            .orElseGet(() -> {
                ContactMemory m = new ContactMemory();
                m.setContactId(contactId);
                return memoryRepository.save(m);
            });
    }

    /** Cached compact brief injected into Claude dynamic context. */
    public String buildBriefForPrompt(Long contactId) {
        if (contactId == null) return "";
        String key = "memory:brief:" + contactId;
        return cache.get(key).orElseGet(() -> {
            ContactMemory memory = memoryRepository.findByContactId(contactId).orElse(null);
            if (memory == null || memory.getRelationshipBrief() == null || memory.getRelationshipBrief().isBlank()) {
                return "";
            }
            StringBuilder sb = new StringBuilder("Relationship memory:\n");
            sb.append(memory.getRelationshipBrief().trim());
            if (memory.getOpenCommitments() != null && !memory.getOpenCommitments().isBlank()) {
                sb.append("\nOpen commitments: ").append(memory.getOpenCommitments().trim());
            }
            if (memory.getLastInteractionSummary() != null && !memory.getLastInteractionSummary().isBlank()) {
                sb.append("\nLast interaction: ").append(memory.getLastInteractionSummary().trim());
            }
            String text = sb.toString();
            cache.put(key, text, Duration.ofMinutes(15));
            return text;
        });
    }

    @Transactional
    public void recordInteraction(Contact sender, IncomingMessage message, AiAnalysisResult analysis) {
        if (sender == null) return;

        ContactMemory memory = getOrCreate(sender.getId());
        memory.setMessageCount(memory.getMessageCount() + 1);
        memory.setLastInteractionAt(LocalDateTime.now());
        memory.setLastUrgency(analysis.getUrgency());
        if ("HIGH".equalsIgnoreCase(analysis.getUrgency())) {
            memory.setHighUrgencyCount(memory.getHighUrgencyCount() + 1);
        }
        if (analysis.getSummary() != null) {
            String summary = analysis.getSummary().trim();
            memory.setLastInteractionSummary(summary.length() > 480 ? summary.substring(0, 480) + "…" : summary);
        }
        if (analysis.getSuggestedAction() != null) {
            String topic = analysis.getSuggestedAction() + (analysis.getActionDetail() != null
                ? ": " + truncate(analysis.getActionDetail(), 80) : "");
            memory.setTypicalTopics(appendTopic(memory.getTypicalTopics(), topic));
        }
        memoryRepository.save(memory);
        cache.evict("memory:brief:" + sender.getId());
    }

    @Transactional
    public int refreshStaleBriefs(int maxContacts) {
        LocalDateTime cutoff = LocalDateTime.now().minusDays(7);
        List<ContactMemory> stale = memoryRepository
            .findByBriefRefreshedAtBeforeOrBriefRefreshedAtIsNull(cutoff);

        int refreshed = 0;
        for (ContactMemory memory : stale) {
            if (refreshed >= maxContacts) break;
            if (memory.getBriefRefreshedAt() != null
                && memory.getLastInteractionAt() != null
                && !memory.getLastInteractionAt().isAfter(memory.getBriefRefreshedAt())) {
                continue;
            }
            refreshBrief(memory.getContactId());
            refreshed++;
        }
        return refreshed;
    }

    @Transactional
    public ContactMemory refreshBrief(Long contactId) {
        ContactMemory memory = getOrCreate(contactId);
        List<Note> notes = noteRepository.findByContactIdOrderByCreatedAtDesc(contactId, PageRequest.of(0, 10));
        List<Task> pending = taskRepository.findByStatusOrderByCreatedAtDesc("PENDING");

        List<String> commitments = new ArrayList<>();
        List<String> noteLines = new ArrayList<>();
        for (Note n : notes) {
            String text = (n.getTitle() != null ? n.getTitle() : "") + " " + (n.getContent() != null ? n.getContent() : "");
            if (ACTION_KEYWORDS.matcher(text).find()) {
                commitments.add(truncate(n.getTitle() != null ? n.getTitle() : "Note", 60));
            }
            if (noteLines.size() < 3) {
                noteLines.add(truncate(n.getContent(), 120));
            }
        }

        List<String> taskLines = new ArrayList<>();
        for (Task t : pending) {
            if (taskLines.size() >= 3) break;
            taskLines.add(truncate(t.getTitle(), 80));
        }

        String topics = topTfTopics(contactId, 8);
        if (topics != null && !topics.isBlank()) {
            memory.setTypicalTopics(topics);
        }

        StringBuilder brief = new StringBuilder();
        brief.append("Contact history: ").append(memory.getMessageCount()).append(" messages");
        if (memory.getHighUrgencyCount() > 0) {
            brief.append(", ").append(memory.getHighUrgencyCount()).append(" high-urgency");
        }
        if (memory.getLastInteractionAt() != null) {
            brief.append(". Last interaction: ").append(memory.getLastInteractionAt());
        }
        if (!noteLines.isEmpty()) {
            brief.append(". Recent notes: ").append(String.join(" | ", noteLines));
        }
        if (!taskLines.isEmpty()) {
            brief.append(". Pending tasks: ").append(String.join(" | ", taskLines));
        }
        if (memory.getTypicalTopics() != null && !memory.getTypicalTopics().isBlank()) {
            brief.append(". Typical topics: ").append(truncate(memory.getTypicalTopics(), 150));
        }
        // llmBriefEnabled reserved for optional premium rewrite; heuristic always available.
        if (llmBriefEnabled) {
            brief.append(".");
        }
        memory.setRelationshipBrief(brief.toString());
        memory.setOpenCommitments(commitments.isEmpty() ? null : String.join("; ", commitments));
        memory.setBriefRefreshedAt(LocalDateTime.now());
        ContactMemory saved = memoryRepository.save(memory);
        cache.evict("memory:brief:" + contactId);
        return saved;
    }

    String topTfTopics(Long contactId, int limit) {
        List<String> docs = new ArrayList<>();
        for (EmailMessageRecord m : emailMessageRepository.findTop100ByOrderByIngestedAtDesc()) {
            if (Objects.equals(m.getContactId(), contactId) && m.getBodyText() != null) {
                docs.add(m.getBodyText());
            }
        }
        for (WhatsAppMessageRecord m : whatsAppMessageRepository.findTop500ByOrderByIngestedAtDesc()) {
            if (Objects.equals(m.getContactId(), contactId) && m.getBodyText() != null) {
                docs.add(m.getBodyText());
            }
        }
        if (docs.isEmpty()) return null;
        Map<String, Integer> tf = new HashMap<>();
        Set<String> stop = Set.of("the", "and", "for", "you", "that", "this", "with", "from", "have", "are", "was");
        for (String doc : docs) {
            Set<String> seen = new HashSet<>();
            for (String tok : doc.toLowerCase(Locale.ROOT).split("[^a-zA-Z\u0980-\u09FF]+")) {
                if (tok.length() < 4 || stop.contains(tok)) continue;
                if (seen.add(tok)) tf.merge(tok, 1, Integer::sum);
            }
        }
        return tf.entrySet().stream()
            .sorted((a, b) -> Integer.compare(b.getValue(), a.getValue()))
            .limit(limit)
            .map(Map.Entry::getKey)
            .collect(Collectors.joining(", "));
    }

    private static String appendTopic(String existing, String topic) {
        if (topic == null || topic.isBlank()) return existing;
        if (existing == null || existing.isBlank()) return topic;
        String combined = existing + " | " + topic;
        return combined.length() > 450 ? combined.substring(0, 450) + "…" : combined;
    }

    private static String truncate(String s, int max) {
        if (s == null || s.isBlank()) return "";
        return s.length() <= max ? s : s.substring(0, max) + "…";
    }
}
