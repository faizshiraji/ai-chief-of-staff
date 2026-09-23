package com.stardust.assistant.register;

import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SubjectNormalizerTest {

    @Test
    void stripsRepeatedPrefixes() {
        assertEquals("budget approval", SubjectNormalizer.normalize("Re: FW: Fwd: AW: [External] Budget Approval"));
    }

    @Test
    void detectsGenericSubjects() {
        assertTrue(SubjectNormalizer.isGeneric(""));
        assertTrue(SubjectNormalizer.isGeneric(SubjectNormalizer.normalize("(no subject)")));
        assertFalse(SubjectNormalizer.isGeneric(SubjectNormalizer.normalize("KTBL pilot")));
    }
}

class ConversationSegmentationTest {

    @Test
    void emailSplitsOn30DayGap() {
        var points = List.of(
            new ConversationSegmentation.MessagePoint(LocalDateTime.of(2026, 1, 1, 10, 0), "A", "first"),
            new ConversationSegmentation.MessagePoint(LocalDateTime.of(2026, 1, 5, 10, 0), "A", "mid"),
            new ConversationSegmentation.MessagePoint(LocalDateTime.of(2026, 3, 1, 10, 0), "A", "late")
        );
        var segs = ConversationSegmentation.segmentEmail("ktbl pilot", 1L, "a@x.com", points);
        assertEquals(2, segs.size());
        assertEquals(2, segs.get(0).msgCount());
        assertEquals(1, segs.get(1).msgCount());
    }

    @Test
    void whatsAppSplitsOn72HourGap() {
        var points = List.of(
            new ConversationSegmentation.MessagePoint(LocalDateTime.of(2026, 1, 1, 10, 0), "A", "a"),
            new ConversationSegmentation.MessagePoint(LocalDateTime.of(2026, 1, 2, 10, 0), "A", "b"),
            new ConversationSegmentation.MessagePoint(LocalDateTime.of(2026, 1, 10, 10, 0), "A", "c")
        );
        var segs = ConversationSegmentation.segmentWhatsApp(9L, "8801", points);
        assertEquals(2, segs.size());
        assertTrue(segs.get(0).convKey().startsWith("W:c9"));
    }

    @Test
    void groupChatKeysOffChatId() {
        var points = List.of(
            new ConversationSegmentation.MessagePoint(LocalDateTime.of(2026, 1, 1, 10, 0), "A", "hi")
        );
        var segs = ConversationSegmentation.segmentWhatsAppGroup("120363@g.us", points);
        assertEquals(1, segs.size());
        assertTrue(segs.get(0).convKey().startsWith("W:g:120363_g_us")
            || segs.get(0).convKey().contains("120363"));
    }

    @Test
    void digestCapsAt600() {
        String longText = "x".repeat(400);
        var points = List.of(
            new ConversationSegmentation.MessagePoint(LocalDateTime.of(2026, 1, 1, 10, 0), "A", longText),
            new ConversationSegmentation.MessagePoint(LocalDateTime.of(2026, 1, 1, 11, 0), "A", longText),
            new ConversationSegmentation.MessagePoint(LocalDateTime.of(2026, 1, 1, 12, 0), "A", longText),
            new ConversationSegmentation.MessagePoint(LocalDateTime.of(2026, 1, 1, 13, 0), "A", longText)
        );
        var segs = ConversationSegmentation.segmentWhatsApp(1L, "p", points);
        assertEquals(1, segs.size());
        assertTrue(segs.get(0).digest().length() <= 600);
    }
}

class ProjectLabelParseTest {

    @Test
    void parsesCidLabelConf() {
        var parsed = ProjectLabelService.parseLabelLine("42|MiME Connect|4\n", "42");
        assertNotNull(parsed);
        assertEquals(42L, parsed.convId());
        assertEquals("MiME Connect", parsed.label());
        assertEquals(4, parsed.conf());
    }
}

class DigestBodyCleanerTest {

    @Test
    void stripsHtmlAndQuotes() {
        String cleaned = DigestBodyCleaner.clean("<p>Hello</p>\n> quoted\nThanks,\nBob", 300);
        assertTrue(cleaned.contains("Hello"));
        assertFalse(cleaned.contains("<p>"));
        assertFalse(cleaned.toLowerCase().contains("thanks"));
    }
}

class RegisterPromptLoaderTest {

    @Test
    void extractsLabelFence() {
        String md = "## 1) Project label\n\n```\nLINE ONE\n```\n";
        assertEquals("LINE ONE", RegisterPromptLoader.parseCodeFenceAfter(md, "Project label"));
    }
}
