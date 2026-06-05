package com.stardust.assistant.memory;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/profile/contacts")
@RequiredArgsConstructor
@Tag(name = "Profile", description = "Per-contact relationship memory")
public class ContactMemoryController {

    private final ContactMemoryService contactMemoryService;
    private final ContactMemoryRepository memoryRepository;

    @GetMapping("/{contactId}/memory")
    @Operation(summary = "Get relationship memory for a contact")
    public ContactMemory get(@PathVariable Long contactId) {
        return memoryRepository.findByContactId(contactId)
            .orElseGet(() -> contactMemoryService.getOrCreate(contactId));
    }

    @PostMapping("/{contactId}/memory/refresh")
    @Operation(summary = "Rebuild relationship brief from local notes/tasks")
    public ContactMemory refresh(@PathVariable Long contactId) {
        return contactMemoryService.refreshBrief(contactId);
    }
}
