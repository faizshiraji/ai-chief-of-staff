package com.stardust.assistant.connector.exchange;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public record ExchangeAppointmentDto(
    String externalId,
    String title,
    String description,
    String location,
    LocalDateTime startAt,
    LocalDateTime endAt,
    boolean allDay,
    List<String> attendeeEmails
) {
    public ExchangeAppointmentDto {
        attendeeEmails = attendeeEmails != null ? List.copyOf(attendeeEmails) : List.of();
    }

    public static Builder builder() {
        return new Builder();
    }

    public static final class Builder {
        private String externalId;
        private String title;
        private String description;
        private String location;
        private LocalDateTime startAt;
        private LocalDateTime endAt;
        private boolean allDay;
        private final List<String> attendeeEmails = new ArrayList<>();

        public Builder externalId(String value) { this.externalId = value; return this; }
        public Builder title(String value) { this.title = value; return this; }
        public Builder description(String value) { this.description = value; return this; }
        public Builder location(String value) { this.location = value; return this; }
        public Builder startAt(LocalDateTime value) { this.startAt = value; return this; }
        public Builder endAt(LocalDateTime value) { this.endAt = value; return this; }
        public Builder allDay(boolean value) { this.allDay = value; return this; }
        public Builder attendeeEmail(String value) {
            if (value != null && !value.isBlank()) attendeeEmails.add(value.trim().toLowerCase());
            return this;
        }

        public ExchangeAppointmentDto build() {
            return new ExchangeAppointmentDto(
                externalId, title, description, location, startAt, endAt, allDay, attendeeEmails);
        }
    }
}
