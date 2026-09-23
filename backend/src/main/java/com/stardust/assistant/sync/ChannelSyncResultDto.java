package com.stardust.assistant.sync;

import lombok.Builder;
import lombok.Data;

import java.util.LinkedHashMap;
import java.util.Map;

@Data
@Builder
public class ChannelSyncResultDto {

    /** WHATSAPP, EXCHANGE_MAIL, EXCHANGE_CALENDAR, JIRA, UNKNOWN_SENDERS */
    private String channel;

    /** SUCCESS, SKIPPED, ERROR */
    private String status;

    private String message;

    @Builder.Default
    private Map<String, Object> stats = new LinkedHashMap<>();

    private long durationMs;
}
