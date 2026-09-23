package com.stardust.assistant.routing;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ExtractiveSummaryServiceTest {

    private final ExtractiveSummaryService svc = new ExtractiveSummaryService();

    @Test
    void shortMessageReturnsItself() {
        String body = "Please send the invoice today";
        assertEquals(body, svc.summarize(body));
        assertFalse(svc.needsLlmSummary(body));
    }

    @Test
    void skipsGreetingSentence() {
        String body = "Hi there. We need the report by Friday and also the budget sheet for Q2 planning next week together with the updated forecast numbers from finance before the board review session.";
        String summary = svc.summarize(body);
        assertFalse(summary.toLowerCase().startsWith("hi"));
        assertTrue(summary.toLowerCase().contains("report") || summary.toLowerCase().contains("friday"));
    }

    @Test
    void longNeedsLlm() {
        String body = String.join(" ", java.util.Collections.nCopies(160, "word"));
        assertTrue(svc.needsLlmSummary(body));
    }
}
