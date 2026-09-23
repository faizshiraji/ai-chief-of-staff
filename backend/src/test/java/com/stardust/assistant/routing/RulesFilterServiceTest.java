package com.stardust.assistant.routing;

import com.stardust.assistant.contact.Contact;
import com.stardust.assistant.dto.IncomingMessage;
import com.stardust.assistant.settings.claude.ClaudeRuntimeConfig;
import com.stardust.assistant.settings.claude.ClaudeSettingsService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@org.mockito.junit.jupiter.MockitoSettings(strictness = org.mockito.quality.Strictness.LENIENT)
class RulesFilterServiceTest {

    @Mock ClaudeSettingsService claudeSettingsService;
    RulesFilterService service;

    @BeforeEach
    void setUp() {
        service = new RulesFilterService(claudeSettingsService);
        ReflectionTestUtils.setField(service, "modeRaw", "ON");
        ReflectionTestUtils.setField(service, "ackPhrasesRaw",
            "ok,okay,thanks,thank you,got it,hmm,acha,thik ache,dhonnobad,thik");
        when(claudeSettingsService.getRuntimeConfig()).thenReturn(
            ClaudeRuntimeConfig.builder().sonnetPriorityThreshold(1).build());
    }

    @Test
    void neverSkipsP1() {
        IncomingMessage msg = wa("ok");
        Contact p1 = new Contact();
        p1.setPriority(1);
        assertFalse(service.evaluate(msg, p1, 1).skip());
    }

    @Test
    void skipsShortAck() {
        assertTrue(service.evaluate(wa("thik ache"), null, 3).skip());
        assertEquals("ACK_SHORT", service.evaluate(wa("thanks"), null, 3).reason());
    }

    @Test
    void skipsEmojiOnly() {
        RulesFilterService.Decision d = service.evaluate(wa("👍🙏"), null, 3);
        assertTrue(d.skip());
        assertEquals("EMOJI_ONLY", d.reason());
    }

    @Test
    void skipsMediaOnlyWa() {
        IncomingMessage msg = wa("");
        msg.setHasMedia(true);
        assertEquals("MEDIA_ONLY", service.evaluate(msg, null, 3).reason());
    }

    @Test
    void skipsNoreplyEmail() {
        IncomingMessage msg = email("Hello", "Update");
        msg.setSenderEmail("noreply@vendor.com");
        assertEquals("NOREPLY_SENDER", service.evaluate(msg, null, 3).reason());
    }

    @Test
    void skipsOtp() {
        IncomingMessage msg = email("Your OTP is 123456", "Verification");
        assertEquals("OTP", service.evaluate(msg, null, 3).reason());
    }

    @Test
    void skipsNewsletterUnknown() {
        IncomingMessage msg = email("Click unsubscribe to leave newsletter", "News");
        msg.setSenderEmail("marketing@news.example");
        assertEquals("NEWSLETTER_UNKNOWN", service.evaluate(msg, null, 3).reason());
    }

    @Test
    void offModeNeverSkips() {
        ReflectionTestUtils.setField(service, "modeRaw", "OFF");
        assertFalse(service.evaluate(wa("ok"), null, 3).skip());
    }

    @Test
    void shadowVsOnHelpers() {
        ReflectionTestUtils.setField(service, "modeRaw", "SHADOW");
        RulesFilterService.Decision d = service.evaluate(wa("ok"), null, 3);
        assertTrue(d.skip());
        assertTrue(service.isShadowSkip(d));
        assertFalse(service.shouldSkipLlm(d));
        ReflectionTestUtils.setField(service, "modeRaw", "ON");
        assertTrue(service.shouldSkipLlm(d));
    }

    private static IncomingMessage wa(String body) {
        IncomingMessage m = new IncomingMessage();
        m.setSource("whatsapp");
        m.setContent(body);
        m.setSenderName("X");
        return m;
    }

    private static IncomingMessage email(String body, String subject) {
        IncomingMessage m = new IncomingMessage();
        m.setSource("email");
        m.setContent(body);
        m.setSubject(subject);
        m.setSenderEmail("user@example.com");
        return m;
    }
}
