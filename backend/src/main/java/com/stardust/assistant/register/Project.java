package com.stardust.assistant.register;

import jakarta.persistence.*;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(
    name = "projects",
    uniqueConstraints = @UniqueConstraint(name = "uk_projects_name", columnNames = "name")
)
@Data
public class Project {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 160)
    private String name;

    @Column(columnDefinition = "TEXT")
    private String aliases;

    @Column(length = 2)
    private String priority;

    @Column(length = 10)
    private String status;

    private LocalDate startAt;
    private LocalDate lastUpdateAt;

    @Column(length = 200)
    private String lastUpdate;

    @Column(length = 150)
    private String nextAction;

    private Long ownerContactId;

    @Column(length = 32)
    private String jiraProjectKey;

    @Column(nullable = false)
    private boolean uncertain;

    private LocalDateTime reviewedAt;
}
