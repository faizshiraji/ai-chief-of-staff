package com.stardust.assistant.ai;

import com.stardust.assistant.contact.Contact;
import com.stardust.assistant.dto.AiAnalysisResult;
import com.stardust.assistant.dto.IncomingMessage;
import com.stardust.assistant.message.MailDirection;
import com.stardust.assistant.message.MailFolder;
import com.stardust.assistant.note.NoteRepository;
import com.stardust.assistant.task.TaskRepository;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;

class TaskEligibilityOutboundTest {

    @Test
    void rejectsOutboundEvenWhenActionableHigh() {
        TaskEligibilityService service = new TaskEligibilityService(
            mock(NoteRepository.class), mock(TaskRepository.class));

        IncomingMessage outbound = new IncomingMessage();
        outbound.setFolder(MailFolder.SENT);
        outbound.setDirection(MailDirection.OUTBOUND);

        AiAnalysisResult analysis = new AiAnalysisResult();
        analysis.setSuggestedAction("TASK");
        analysis.setUrgency("HIGH");
        analysis.setOriginalMessage(outbound);
        analysis.setAnalysisStatus(AnalysisStatus.ANALYZED);

        Contact sender = new Contact();
        sender.setName("Someone");
        sender.setPriority(1);

        assertFalse(service.shouldAutoCreateTask(analysis, sender));
        assertNull(service.explainAutoCreate(analysis, sender));
    }

    @Test
    void allowsInboundHighActionable() {
        TaskEligibilityService service = new TaskEligibilityService(
            mock(NoteRepository.class), mock(TaskRepository.class));

        IncomingMessage inbound = new IncomingMessage();
        inbound.setFolder(MailFolder.INBOX);
        inbound.setDirection(MailDirection.INBOUND);

        AiAnalysisResult analysis = new AiAnalysisResult();
        analysis.setSuggestedAction("TASK");
        analysis.setUrgency("HIGH");
        analysis.setOriginalMessage(inbound);
        analysis.setAnalysisStatus(AnalysisStatus.ANALYZED);

        assertTrue(service.shouldAutoCreateTask(analysis, null));
    }
}
