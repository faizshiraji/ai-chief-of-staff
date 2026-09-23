package com.stardust.assistant.routing;

import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class DeadlineExtractorTest {

    private final DeadlineExtractor extractor = new DeadlineExtractor();
    private final LocalDateTime ref = LocalDateTime.of(2026, 6, 15, 10, 0); // Monday

    @Test
    void extractsEnglishByDate() {
        assertPresent(extractor.extract("Please finish by 20/06/2026", ref));
        assertPresent(extractor.extract("deadline: 25-06-26", ref));
        assertPresent(extractor.extract("due 01.07.2026 evening", ref));
    }

    @Test
    void extractsBanglaDigits() {
        Optional<DeadlineExtractor.Deadline> d = extractor.extract("তারিখ ২০/০৬/২০২৬", ref);
        assertTrue(d.isPresent());
        assertEquals(20, d.get().at().getDayOfMonth());
    }

    @Test
    void extractsRelativeBanglishAndEnglish() {
        assertEquals(15, extractor.extract("ajke pathao", ref).orElseThrow().at().getDayOfMonth());
        assertEquals(16, extractor.extract("kal meeting", ref).orElseThrow().at().getDayOfMonth());
        assertEquals(17, extractor.extract("porshu deliver", ref).orElseThrow().at().getDayOfMonth());
        assertEquals(15, extractor.extract("need this today", ref).orElseThrow().at().getDayOfMonth());
        assertEquals(16, extractor.extract("tomorrow morning", ref).orElseThrow().at().getDayOfMonth());
        assertEquals(17, extractor.extract("day after tomorrow", ref).orElseThrow().at().getDayOfMonth());
        assertEquals(16, extractor.extract("kalke call dibo", ref).orElseThrow().at().getDayOfMonth());
        assertEquals(15, extractor.extract("aaj last date", ref).orElseThrow().at().getDayOfMonth());
    }

    @Test
    void extractsWeekdays() {
        assertPresent(extractor.extract("shombar e pathaben", ref));
        assertPresent(extractor.extract("please by friday", ref));
        assertPresent(extractor.extract("robibar meeting", ref));
        assertPresent(extractor.extract("budhbar deadline", ref));
        assertPresent(extractor.extract("shukrobar update", ref));
        assertPresent(extractor.extract("mongolbar follow up", ref));
        assertPresent(extractor.extract("brihospoti sync", ref));
        assertPresent(extractor.extract("shonibar release", ref));
        assertPresent(extractor.extract("next monday please", ref));
        assertPresent(extractor.extract("tuesday delivery", ref));
    }

    @Test
    void extractsInNDays() {
        assertEquals(18, extractor.extract("in 3 days please", ref).orElseThrow().at().getDayOfMonth());
        assertEquals(17, extractor.extract("in 2 days", ref).orElseThrow().at().getDayOfMonth());
        assertEquals(16, extractor.extract("in 1 day", ref).orElseThrow().at().getDayOfMonth());
    }

    @Test
    void normalizeDigitsHelper() {
        assertEquals("2026-06-20", DeadlineExtractor.normalizeDigits("২০২৬-০৬-২০"));
    }

    @Test
    void emptyOrNoiseReturnsEmpty() {
        assertTrue(extractor.extract("", ref).isEmpty());
        assertTrue(extractor.extract("just saying hi", ref).isEmpty());
        assertTrue(extractor.extract(null, ref).isEmpty());
    }

    @Test
    void reminderMinutesPositive() {
        var d = extractor.extract("by 20/06/2026", ref).orElseThrow();
        assertTrue(d.reminderMinutes() >= 15);
        assertNotNull(d.label());
    }

    private static void assertPresent(Optional<?> o) {
        assertTrue(o.isPresent());
    }
}
