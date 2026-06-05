package com.stardust.assistant.search;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class SearchHitDto {
    private String type;
    private Long id;
    private String title;
    private String snippet;
    private String route;
    private LocalDateTime timestamp;
}
