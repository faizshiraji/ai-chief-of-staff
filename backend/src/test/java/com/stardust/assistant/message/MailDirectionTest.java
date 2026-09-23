package com.stardust.assistant.message;

import com.stardust.assistant.dto.IncomingMessage;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class MailDirectionTest {

    @Test
    void primaryToTakesFirstAddress() {
        assertEquals("a@x.com", MailDirection.primaryTo("a@x.com,b@y.com"));
        assertNull(MailDirection.primaryTo(null));
        assertNull(MailDirection.primaryTo("  "));
    }

    @Test
    void isOutboundFromDirectionOrFolder() {
        IncomingMessage byDir = new IncomingMessage();
        byDir.setDirection(MailDirection.OUTBOUND);
        assertTrue(MailDirection.isOutbound(byDir));

        IncomingMessage byFolder = new IncomingMessage();
        byFolder.setFolder(MailFolder.SENT);
        assertTrue(MailDirection.isOutbound(byFolder));

        IncomingMessage inbound = new IncomingMessage();
        inbound.setFolder(MailFolder.INBOX);
        inbound.setDirection(MailDirection.INBOUND);
        assertFalse(MailDirection.isOutbound(inbound));
    }
}
