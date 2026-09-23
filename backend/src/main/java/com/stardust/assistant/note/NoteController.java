package com.stardust.assistant.note;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.stardust.assistant.cache.AppCacheService;
import com.stardust.assistant.memory.ContactMemoryService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@RestController
@RequestMapping("/api/notes")
@RequiredArgsConstructor
@Tag(name = "Notes", description = "Free-text meeting notes / instructions attached to contacts or messages")
public class NoteController {

    private final NoteRepository noteRepository;
    private final ContactMemoryService contactMemoryService;
    private final AppCacheService cache;

    @GetMapping
    @Operation(summary = "List/search notes")
    public List<Note> list(
        @RequestParam(required = false) Long contactId,
        @RequestParam(required = false) MessageSource messageSource,
        @RequestParam(required = false) Long messageRecordId,
        @RequestParam(required = false) String q,
        @RequestParam(defaultValue = "200") int limit
    ) {
        int safeLimit = Math.max(1, Math.min(limit, 500));
        String query = (q == null || q.isBlank()) ? null : q.trim();
        return noteRepository.search(contactId, messageSource, messageRecordId, query, PageRequest.of(0, safeLimit));
    }

    @PostMapping
    @Operation(summary = "Create note")
    public Note create(@RequestBody NoteRequest request) {
        validate(request);
        Note note = new Note();
        map(note, request);
        Note saved = noteRepository.save(note);
        refreshContactContext(saved.getContactId());
        return saved;
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update note")
    public Note update(@PathVariable Long id, @RequestBody NoteRequest request) {
        validate(request);
        Note note = noteRepository.findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Note not found"));
        Long previousContactId = note.getContactId();
        map(note, request);
        Note saved = noteRepository.save(note);
        refreshContactContext(previousContactId);
        refreshContactContext(saved.getContactId());
        return saved;
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete note")
    public void delete(@PathVariable Long id) {
        Note note = noteRepository.findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Note not found"));
        Long contactId = note.getContactId();
        noteRepository.delete(note);
        refreshContactContext(contactId);
    }

    private void refreshContactContext(Long contactId) {
        if (contactId == null) {
            return;
        }
        cache.evict("memory:brief:" + contactId);
        cache.evictPrefix("context:dynamic:" + contactId);
        contactMemoryService.refreshBrief(contactId);
    }

    private void validate(NoteRequest request) {
        if (request.getContent() == null || request.getContent().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Content is required");
        }
        if (request.getMessageRecordId() != null && request.getMessageSource() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "messageSource is required when messageRecordId is set");
        }
    }

    private void map(Note note, NoteRequest request) {
        note.setContactId(request.getContactId());
        note.setMessageSource(request.getMessageSource());
        note.setMessageRecordId(request.getMessageRecordId());
        note.setTitle(request.getTitle() != null && !request.getTitle().isBlank() ? request.getTitle().trim() : null);
        note.setContent(request.getContent().trim());
    }
}

