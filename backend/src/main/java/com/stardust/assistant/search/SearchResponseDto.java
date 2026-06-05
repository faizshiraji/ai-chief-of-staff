package com.stardust.assistant.search;

import lombok.Data;

import java.util.List;
import java.util.Map;

@Data
public class SearchResponseDto {
    private String query;
    private List<SearchHitDto> results;
    private Map<String, Integer> countsByType;
}
