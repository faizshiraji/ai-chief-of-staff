package com.stardust.assistant.ai;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class InputHygieneTest {

    @Test
    void emptyWithoutMediaIsSkipped() {
        assertNull(InputHygiene.prepare("   ", false, 4000));
    }

    @Test
    void mediaOnlyUsesPlaceholder() {
        assertEquals(InputHygiene.MEDIA_PLACEHOLDER, InputHygiene.prepare("", true, 4000));
    }

    @Test
    void dropsBrokenSurrogateAndTruncates() {
        String broken = "Hello \uD800 world " + "x".repeat(50);
        String cleaned = InputHygiene.prepare(broken, false, 200);
        assertFalse(cleaned.contains("\uD800"));
        assertTrue(cleaned.startsWith("Hello  world"));
        assertTrue(cleaned.length() <= 200);
    }
}
