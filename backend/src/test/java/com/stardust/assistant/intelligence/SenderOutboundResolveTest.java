package com.stardust.assistant.intelligence;

import com.stardust.assistant.dto.IncomingMessage;
import com.stardust.assistant.message.MailDirection;
import com.stardust.assistant.message.MailFolder;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SenderOutboundResolveTest {

    @Test
    void counterpartLookupUsesPrimaryTo() {
        IncomingMessage sent = new IncomingMessage();
        sent.setFolder(MailFolder.SENT);
        sent.setDirection(MailDirection.OUTBOUND);
        sent.setSenderEmail("faiz@cg-bd.com");
        sent.setSenderName("Faiz");
        sent.setToEmails("alice@example.com,bob@example.com");

        IncomingMessage lookup = SenderIntelligenceService.counterpartLookup(sent);
        assertEquals("alice@example.com", lookup.getSenderEmail());
        assertEquals("alice@example.com", lookup.getSenderName());
        assertEquals(MailDirection.OUTBOUND, lookup.getDirection());
    }

    @Test
    void counterpartLookupLeavesInboundAlone() {
        IncomingMessage inbound = new IncomingMessage();
        inbound.setFolder(MailFolder.INBOX);
        inbound.setSenderEmail("alice@example.com");
        assertSame(inbound, SenderIntelligenceService.counterpartLookup(inbound));
    }
}
