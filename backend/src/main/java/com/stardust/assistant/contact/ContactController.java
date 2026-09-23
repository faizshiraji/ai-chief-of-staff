package com.stardust.assistant.contact;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.stardust.assistant.cache.AppCacheService;
import com.stardust.assistant.cache.ContactListCacheService;
import com.stardust.assistant.intelligence.UnknownSenderSyncService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@RestController
@RequestMapping("/api/contacts")
@RequiredArgsConstructor
@Tag(name = "Contacts", description = "P1–P3 contact management for AI routing and delegation")
public class ContactController {

    private final ContactRepository contactRepository;
    private final ContactListCacheService contactListCacheService;
    private final AppCacheService appCacheService;
    private final UnknownSenderSyncService unknownSenderSyncService;
    private final DuplicateContactReportService duplicateContactReportService;

    @GetMapping
    @Operation(summary = "List contacts")
    public List<Contact> list(@RequestParam(defaultValue = "false") boolean includeInactive) {
        if (includeInactive) {
            return contactRepository.findAll();
        }
        return contactRepository.findByActiveTrue();
    }

    @GetMapping("/duplicates")
    @Operation(summary = "Read-only suggested merges (same name; email-only vs phone-only). No auto-merge.")
    public List<DuplicateContactPairDto> duplicates() {
        return duplicateContactReportService.findSuggestedMerges();
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get contact by id")
    public Contact get(@PathVariable Long id) {
        return contactRepository.findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Contact not found"));
    }

    @PostMapping
    @Operation(summary = "Create contact")
    public Contact create(@RequestBody ContactRequest request) {
        validate(request);
        Contact contact = mapToEntity(new Contact(), request);
        contact.setActive(true);
        Contact saved = contactRepository.save(contact);
        invalidateContactCaches(saved.getId());
        unknownSenderSyncService.syncPending();
        return saved;
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update contact")
    public Contact update(@PathVariable Long id, @RequestBody ContactRequest request) {
        validate(request);
        Contact contact = contactRepository.findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Contact not found"));
        mapToEntity(contact, request);
        if (request.getActive() != null) {
            contact.setActive(request.getActive());
        }
        Contact saved = contactRepository.save(contact);
        invalidateContactCaches(id);
        unknownSenderSyncService.syncPending();
        return saved;
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Soft-delete contact")
    public Contact delete(@PathVariable Long id) {
        Contact contact = contactRepository.findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Contact not found"));
        contact.setActive(false);
        Contact saved = contactRepository.save(contact);
        invalidateContactCaches(id);
        return saved;
    }

    private void invalidateContactCaches(Long contactId) {
        contactListCacheService.invalidate();
        if (contactId != null) {
            appCacheService.evict("memory:brief:" + contactId);
            appCacheService.evictPrefix("context:dynamic:" + contactId);
        }
    }

    private void validate(ContactRequest request) {
        if (request.getName() == null || request.getName().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Name is required");
        }
        if (request.getPriority() < 1 || request.getPriority() > 6) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Priority must be 1–6");
        }
        boolean hasEmail = request.getEmail() != null && !request.getEmail().isBlank();
        boolean hasPhone = !request.resolvedPhoneNumbers().isEmpty();
        if (!hasEmail && !hasPhone) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "At least one of email or phone is required");
        }
    }

    private Contact mapToEntity(Contact contact, ContactRequest request) {
        contact.setName(request.getName());
        contact.setEmail(request.getEmail());
        contact.setPhoneNumbers(request.resolvedPhoneNumbers());
        contact.setPriority(request.getPriority());
        contact.setRole(request.getRole());
        contact.setRelationship(request.getRelationship());
        contact.setTags(request.getTags());
        if (request.getAnalysisNotes() != null) {
            contact.setAnalysisNotes(request.getAnalysisNotes().isBlank() ? null : request.getAnalysisNotes().trim());
        }
        if (request.getStarred() != null) {
            contact.setStarred(request.getStarred());
        }
        return contact;
    }
}
