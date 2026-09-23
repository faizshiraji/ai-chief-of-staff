package com.stardust.assistant.connector.exchange;

import com.stardust.assistant.dto.IncomingMessage;

import java.time.LocalDateTime;
import java.util.List;

public record InboxFetchPage(
    List<IncomingMessage> messages,
    int nextOffset,
    LocalDateTime nextCursor,
    boolean moreAvailable,
    String nextSyncState
) {
    public InboxFetchPage(List<IncomingMessage> messages, int nextOffset,
                          LocalDateTime nextCursor, boolean moreAvailable) {
        this(messages, nextOffset, nextCursor, moreAvailable, null);
    }
}
