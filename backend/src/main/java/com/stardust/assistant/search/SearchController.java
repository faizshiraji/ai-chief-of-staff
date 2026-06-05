package com.stardust.assistant.search;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/search")
@RequiredArgsConstructor
@Tag(name = "Search", description = "Global search across messages, notes, tasks, calendar, contacts")
public class SearchController {

    private final SearchService searchService;

    @GetMapping
    @Operation(summary = "Search all entities")
    public SearchResponseDto search(
        @RequestParam String q,
        @RequestParam(defaultValue = "40") int limit
    ) {
        return searchService.search(q, limit);
    }
}
