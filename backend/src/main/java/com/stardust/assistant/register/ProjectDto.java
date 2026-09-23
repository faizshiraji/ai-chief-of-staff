package com.stardust.assistant.register;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
public class ProjectDto {
    private Long id;
    private String name;
    private String aliases;
    private String priority;
    private String status;
    private LocalDate startAt;
    private LocalDate lastUpdateAt;
    private String lastUpdate;
    private String nextAction;
    private Long ownerContactId;
    private String ownerName;
    private String jiraProjectKey;
    private boolean uncertain;
    private LocalDateTime reviewedAt;
}
