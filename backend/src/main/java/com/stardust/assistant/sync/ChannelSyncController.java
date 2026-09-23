package com.stardust.assistant.sync;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/sync")
@RequiredArgsConstructor
@Tag(name = "Channel Sync", description = "Sync all data channels and return a report")
public class ChannelSyncController {

    private final ChannelSyncService channelSyncService;

    @PostMapping("/all")
    @Operation(summary = "Sync all channels", description = "WhatsApp, Exchange mail/calendar, Jira, and unknown sender matching")
    public ChannelSyncReportDto syncAll() {
        return channelSyncService.syncAll();
    }
}
