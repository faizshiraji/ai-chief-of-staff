package com.stardust.assistant.sync;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Data
@Builder
public class ChannelSyncReportDto {

    private LocalDateTime syncedAt;

    private boolean allSucceeded;

    private long totalDurationMs;

    @Builder.Default
    private List<ChannelSyncResultDto> channels = new ArrayList<>();

    /** Totals in the database after sync (emails, whatsapp, calendar events, jira issues). */
    @Builder.Default
    private Map<String, Object> totals = new LinkedHashMap<>();
}
