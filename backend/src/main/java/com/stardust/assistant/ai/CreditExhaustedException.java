package com.stardust.assistant.ai;

/** Anthropic HTTP 400 caused by an empty credit balance. Retryable, not terminal. */
public class CreditExhaustedException extends RuntimeException {

    public CreditExhaustedException(String message) {
        super(message != null ? message : "Anthropic credit balance is too low");
    }
}
