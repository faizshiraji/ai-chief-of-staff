package com.stardust.assistant.intelligence;

import com.stardust.assistant.cache.ContactListCacheService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/profile/unknown-senders")
@RequiredArgsConstructor
@Tag(name = "Profile", description = "Unknown sender classification queue")
public class UnknownSenderController {

    private final UnknownSenderRepository repository;
    private final SenderIntelligenceService senderIntelligenceService;
    private final UnknownSenderSyncService unknownSenderSyncService;
    private final ContactListCacheService contactListCacheService;

    @GetMapping
    @Operation(summary = "List pending unknown senders")
    public List<UnknownSender> listPending() {
        return repository.findByStatusOrderByCreatedAtDesc("PENDING");
    }

    @PostMapping("/sync")
    @Operation(summary = "Re-match pending unknown senders against contacts and auto-link confident matches")
    public Map<String, Object> sync() {
        return unknownSenderSyncService.syncPending();
    }

    @PostMapping("/{id}/classify")
    @Operation(summary = "Link unknown sender to existing or new contact")
    public UnknownSender classify(@PathVariable Long id, @RequestBody ClassifyUnknownSenderRequest request) {
        UnknownSender result = senderIntelligenceService.classify(
            id, request.getContactId(), request.isCreateContact());
        contactListCacheService.invalidate();
        return result;
    }
}
