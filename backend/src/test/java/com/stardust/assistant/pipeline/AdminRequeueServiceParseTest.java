package com.stardust.assistant.pipeline;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AdminRequeueServiceParseTest {

    @Test
    void defaultStatusesWhenBlank() {
        assertEquals(AdminRequeueService.DEFAULT_REQUEUE_STATUSES, AdminRequeueService.parseStatuses(null));
        assertEquals(AdminRequeueService.DEFAULT_REQUEUE_STATUSES, AdminRequeueService.parseStatuses("  "));
    }

    @Test
    void parsesCommaSeparatedStatuses() {
        assertEquals(
            java.util.List.of("API_ERROR_400", "PARSE_ERROR"),
            AdminRequeueService.parseStatuses("api_error_400, parse_error")
        );
    }

    @Test
    void normalizesSourceAliases() {
        assertEquals("ALL", AdminRequeueService.normalizeSource(null));
        assertEquals("WHATSAPP", AdminRequeueService.normalizeSource("WA"));
        assertEquals("EMAIL", AdminRequeueService.normalizeSource("exchange"));
        assertEquals("ALL", AdminRequeueService.normalizeSource("ALL"));
    }
}
