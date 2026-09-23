package com.stardust.assistant.draft;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
@RestController
@RequestMapping("/api/drafts")
@RequiredArgsConstructor
@Tag(name = "Drafts", description = "Outbound message drafts — edit first, send manually only")
public class OutboundDraftController {

    private final OutboundDraftService draftService;
    private final OnDemandDraftService onDemandDraftService;

    @GetMapping
    @Operation(summary = "List pending outbound drafts")
    public List<OutboundDraft> listPending() {
        return draftService.listPending();
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get draft by id")
    public OutboundDraft get(@PathVariable Long id) {
        return draftService.get(id);
    }

    @GetMapping("/message/{recordId}")
    @Operation(summary = "Drafts for a message")
    public List<OutboundDraft> forMessage(@PathVariable Long recordId, @RequestParam String source) {
        return draftService.draftsForMessage(recordId, source);
    }

    @GetMapping("/task/{taskId}")
    @Operation(summary = "Delegation drafts for a task")
    public List<OutboundDraft> forTask(@PathVariable Long taskId) {
        return draftService.draftsForTask(taskId);
    }

    @GetMapping("/by-tasks")
    @Operation(summary = "Delegation drafts for multiple tasks (single query)")
    public Map<Long, List<OutboundDraft>> forTasks(@RequestParam String taskIds) {
        List<Long> ids = Arrays.stream(taskIds.split(","))
            .map(String::trim)
            .filter(s -> !s.isEmpty())
            .map(Long::valueOf)
            .collect(Collectors.toList());
        return draftService.draftsForTasks(ids);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Edit draft body before sending")
    public OutboundDraft update(@PathVariable Long id, @RequestBody DraftUpdateRequest request) {
        return draftService.updateDraft(id, request.getBody(), request.getSubject());
    }

    @PostMapping("/{id}/send")
    @Operation(summary = "Send draft manually (WhatsApp only — never automatic)")
    public OutboundDraft send(@PathVariable Long id) {
        return draftService.sendDraftManual(id);
    }

    @PostMapping("/generate")
    @Operation(summary = "On-demand draft reply for a stored message (additive Phase 7f)")
    public OutboundDraft generate(
        @RequestParam String source,
        @RequestParam Long id
    ) {
        return onDemandDraftService.generate(source, id);
    }

    @Data
    public static class DraftUpdateRequest {
        private String body;
        private String subject;
    }
}
