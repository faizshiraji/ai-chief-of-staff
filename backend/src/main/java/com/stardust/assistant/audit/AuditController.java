package com.stardust.assistant.audit;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/audit")
@RequiredArgsConstructor
@Tag(name = "Audit", description = "Audit trail of AI decisions, user actions, and system events")
public class AuditController {

    private final AuditService auditService;

    @GetMapping
    @Operation(summary = "List audit events")
    public List<AuditEvent> list(
        @RequestParam(required = false) String type,
        @RequestParam(defaultValue = "100") int limit
    ) {
        return auditService.list(type, limit);
    }
}
