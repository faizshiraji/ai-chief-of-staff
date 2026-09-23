package com.stardust.assistant.ai;

import com.stardust.assistant.contact.Contact;
import com.stardust.assistant.dto.AiAnalysisResult;
import com.stardust.assistant.dto.IncomingMessage;
import com.stardust.assistant.message.MailDirection;
import com.stardust.assistant.note.Note;
import com.stardust.assistant.note.NoteRepository;
import com.stardust.assistant.task.TaskRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
public class TaskEligibilityService {

    private static final Pattern ACTION_KEYWORDS = Pattern.compile(
        "(?i)\\b(follow[ -]?up|action required|deadline|must|urgent|asap|by (monday|tuesday|wednesday|thursday|friday|sunday|tomorrow)|remind|pending|waiting for)\\b"
    );

    private final NoteRepository noteRepository;
    private final TaskRepository taskRepository;

    public boolean shouldAutoCreateTask(AiAnalysisResult analysis, Contact sender) {
        return shouldAutoCreateTask(analysis, sender, false);
    }

    public boolean shouldAutoCreateTask(AiAnalysisResult analysis, Contact sender, boolean fromReanalyze) {
        return explainAutoCreate(analysis, sender, fromReanalyze) != null;
    }

    public String explainAutoCreate(AiAnalysisResult analysis, Contact sender) {
        return explainAutoCreate(analysis, sender, false);
    }

    public String explainAutoCreate(AiAnalysisResult analysis, Contact sender, boolean fromReanalyze) {
        if (FailedAnalysisGuard.shouldSkipTaskCreation(analysis)) return null;

        if (analysis == null || analysis.getSuggestedAction() == null) return null;

        if (MailDirection.isOutbound(analysis.getOriginalMessage())) return null;

        String action = analysis.getSuggestedAction().toUpperCase(Locale.ROOT);
        if (action.contains("IGNORE")) return null;

        boolean actionable = action.contains("DELEGATE") || action.contains("TASK") || action.contains("MEETING");
        if (!actionable) return null;

        if (fromReanalyze && isOldMessageWithoutPriorTask(analysis)) {
            return null;
        }

        String urgency = analysis.getUrgency() != null ? analysis.getUrgency().toUpperCase(Locale.ROOT) : "MEDIUM";
        int priority = analysis.getSenderPriority() > 0 ? analysis.getSenderPriority() : 3;

        if ("HIGH".equals(urgency)) {
            return "HIGH urgency with actionable suggestion " + action;
        }
        if ("MEDIUM".equals(urgency) && priority <= 2) {
            return "MEDIUM urgency from P" + priority + " sender with " + action;
        }
        if (action.contains("MEETING") && priority <= 2) {
            return "Meeting request from P" + priority + " sender";
        }
        if (sender != null && hasActionNotes(sender)) {
            return "Action notes on file for sender " + sender.getName();
        }

        return null;
    }

    private boolean isOldMessageWithoutPriorTask(AiAnalysisResult analysis) {
        IncomingMessage message = analysis.getOriginalMessage();
        if (message == null || message.getReceivedAt() == null) return false;
        if (!message.getReceivedAt().isBefore(LocalDateTime.now().minusDays(7))) return false;
        if (analysis.getRecordId() == null) return true;
        String source = normalizeSource(message.getSource());
        return taskRepository.findByMessageRecordIdAndMessageSource(analysis.getRecordId(), source).isEmpty();
    }

    private static String normalizeSource(String source) {
        if (source == null) return "EMAIL";
        String s = source.toUpperCase(Locale.ROOT);
        return s.contains("WHATSAPP") ? "WHATSAPP" : "EMAIL";
    }

    private boolean hasActionNotes(Contact sender) {
        List<Note> notes = noteRepository.findByContactIdOrderByCreatedAtDesc(sender.getId(), PageRequest.of(0, 5));
        for (Note note : notes) {
            String text = ((note.getTitle() != null ? note.getTitle() : "") + " " + (note.getContent() != null ? note.getContent() : ""));
            if (ACTION_KEYWORDS.matcher(text).find()) return true;
        }
        return false;
    }
}
