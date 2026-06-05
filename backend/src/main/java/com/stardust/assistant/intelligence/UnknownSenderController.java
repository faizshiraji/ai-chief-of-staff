package com.stardust.assistant.intelligence;

import com.stardust.assistant.cache.ContactListCacheService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/profile/unknown-senders")
@RequiredArgsConstructor
@Tag(name = "Profile", description = "Unknown sender classification queue")
public class UnknownSenderController {

    private final UnknownSenderRepository repository;
    private final SenderIntelligenceService senderIntelligenceService;
    private final ContactListCacheService contactListCacheService;

    @GetMapping
    @Operation(summary = "List pending unknown senders")
    public List<UnknownSender> listPending() {
        return repository.findByStatusOrderByCreatedAtDesc("PENDING");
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
