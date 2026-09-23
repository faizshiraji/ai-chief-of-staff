package com.stardust.assistant.draft;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class OnDemandDraftServiceTest {

    @Test
    void templateIncludesSenderAndGist() {
        String draft = OnDemandDraftService.buildTemplate("Karim", "Invoice", "Please send invoice", "Need invoice");
        assertTrue(draft.contains("Karim"));
        assertTrue(draft.contains("Invoice"));
        assertTrue(draft.contains("Need invoice"));
    }
}
