package com.stardust.assistant.feedback;

import com.stardust.assistant.feedback.AiFeedbackService.FeedbackRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/feedback")
@RequiredArgsConstructor
@Tag(name = "Feedback", description = "User corrections to AI decisions")
public class AiFeedbackController {

    private final AiFeedbackService feedbackService;

    @PostMapping
    @Operation(summary = "Submit AI feedback")
    public AiFeedback submit(@RequestBody FeedbackRequest request) {
        return feedbackService.submit(request);
    }
}
