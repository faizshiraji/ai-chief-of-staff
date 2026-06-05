package com.stardust.assistant.connector;

public interface MessageDedupService {

    boolean isProcessed(String messageKey);

    void markProcessed(String messageKey, long ttlDays);
}
