package com.stardust.assistant.intelligence;

import lombok.Data;

@Data
public class ClassifyUnknownSenderRequest {
    private Long contactId;
    private boolean createContact;
}
