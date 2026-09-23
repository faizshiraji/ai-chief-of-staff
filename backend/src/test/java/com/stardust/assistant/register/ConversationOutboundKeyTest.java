package com.stardust.assistant.register;

import com.stardust.assistant.message.EmailMessageRecord;
import com.stardust.assistant.message.MailDirection;
import com.stardust.assistant.message.MailFolder;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ConversationOutboundKeyTest {

    @Test
    void outboundGenericKeyPrefersContactThenTo() {
        EmailMessageRecord withContact = new EmailMessageRecord();
        withContact.setFolder(MailFolder.SENT);
        withContact.setDirection(MailDirection.OUTBOUND);
        withContact.setContactId(42L);
        withContact.setSenderEmail("faiz@cg-bd.com");
        withContact.setToEmails("alice@example.com");
        assertEquals("42", ConversationBuilderService.emailCounterpartKey(withContact));

        EmailMessageRecord noContact = new EmailMessageRecord();
        noContact.setFolder(MailFolder.SENT);
        noContact.setDirection(MailDirection.OUTBOUND);
        noContact.setSenderEmail("faiz@cg-bd.com");
        noContact.setToEmails("alice@example.com,bob@example.com");
        assertEquals("alice@example.com", ConversationBuilderService.emailCounterpartKey(noContact));
    }

    @Test
    void personLabelMarksOutbound() {
        EmailMessageRecord sent = new EmailMessageRecord();
        sent.setFolder(MailFolder.SENT);
        sent.setDirection(MailDirection.OUTBOUND);
        sent.setToEmails("alice@example.com");
        sent.setSenderName("Faiz");
        assertEquals("→ alice@example.com", ConversationBuilderService.emailPersonLabel(sent));
    }
}
