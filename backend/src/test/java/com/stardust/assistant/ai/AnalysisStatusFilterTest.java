package com.stardust.assistant.ai;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class AnalysisStatusFilterTest {

    @Test
    void matchesExactAndApiErrorPrefix() {
        assertTrue(AnalysisStatus.matchesStatusFilter("API_ERROR_400", List.of("API_ERROR_400")));
        assertTrue(AnalysisStatus.matchesStatusFilter("API_ERROR_429", List.of("API_ERROR")));
        assertTrue(AnalysisStatus.matchesStatusFilter("PARSE_ERROR", List.of("PARSE_ERROR", "API_ERROR_400")));
        assertFalse(AnalysisStatus.matchesStatusFilter("ANALYZED", List.of("API_ERROR_400")));
    }

    @Test
    void skippedBacklogIsNotReprocessOrMarkableAgain() {
        assertFalse(AnalysisStatus.isReprocessCandidate(AnalysisStatus.SKIPPED_BACKLOG));
        assertFalse(AnalysisStatus.isMarkableBacklog(AnalysisStatus.SKIPPED_BACKLOG));
        assertFalse(AnalysisStatus.isMarkableBacklog(AnalysisStatus.ANALYZED));
        assertTrue(AnalysisStatus.isMarkableBacklog("API_ERROR_400"));
        assertTrue(AnalysisStatus.isMarkableBacklog(AnalysisStatus.PARSE_ERROR));
        assertTrue(AnalysisStatus.isMarkableBacklog(AnalysisStatus.PENDING_RETRY));
    }
}
