package com.stardust.assistant.actioncenter;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/action-center")
@RequiredArgsConstructor
@Tag(name = "Action Center", description = "Unified daily priorities: decisions, waiting, reminders, meetings")
public class ActionCenterController {

    private final ActionCenterService actionCenterService;

    @GetMapping
    @Operation(summary = "Get action center buckets")
    public ActionCenterDto get() {
        return actionCenterService.build();
    }
}
