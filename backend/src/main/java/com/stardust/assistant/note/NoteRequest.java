package com.stardust.assistant.note;

import lombok.Data;

@Data
public class NoteRequest {
    private Long contactId;
    private MessageSource messageSource;
    private Long messageRecordId;
    private String title;
    private String content;
}

