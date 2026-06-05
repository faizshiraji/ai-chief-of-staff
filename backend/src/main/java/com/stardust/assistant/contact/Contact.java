package com.stardust.assistant.contact;

import jakarta.persistence.*;
import lombok.Data;
import java.util.List;

@Entity
@Table(name = "contacts")
@Data
public class Contact {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String name;
    private String email;
    private String phone;      // WhatsApp number with country code

    // 1 = CEO/Senior Boss, 2 = Manager, 3 = Peer/Colleague, 4 = Junior
    private int priority;

    private String role;       // "Finance Analyst", "Project Manager" etc.
    private String relationship; // "boss", "team", "client", "vendor"

    // Skill tags for smart delegation (comma-separated)
    private String tags;       // "pricing,finance,amc"

    private boolean active = true;
    private boolean starred = false;

    // Helper: does this contact have a specific tag?
    public boolean hasTag(String tag) {
        if (tags == null) return false;
        return List.of(tags.split(",")).stream()
            .map(String::trim)
            .anyMatch(t -> t.equalsIgnoreCase(tag));
    }
}
