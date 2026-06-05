package com.stardust.assistant.capture;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import static com.stardust.assistant.capture.QuickCaptureDtos.*;

@RestController
@RequestMapping("/api/capture")
@RequiredArgsConstructor
@Tag(name = "Quick Capture", description = "Parse natural language into notes, tasks, and calendar events")
public class QuickCaptureController {

    private final QuickCaptureService quickCaptureService;

    @PostMapping("/parse")
    @Operation(summary = "Parse quick capture text with AI")
    public ParseResponse parse(@RequestBody ParseRequest request) {
        return quickCaptureService.parse(request != null ? request.getText() : null);
    }

    @PostMapping("/apply")
    @Operation(summary = "Create selected note/task/calendar items")
    public ApplyResponse apply(@RequestBody ApplyRequest request) {
        return quickCaptureService.apply(request);
    }
}
