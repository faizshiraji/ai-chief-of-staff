package com.stardust.assistant.ai;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.concurrent.Semaphore;

/** Caps concurrent Anthropic HTTP calls. */
@Component
public class ClaudeCallGate {

    private final Semaphore permits;

    public ClaudeCallGate(@Value("${claude.api.max-concurrent:3}") int maxConcurrent) {
        this.permits = new Semaphore(Math.max(1, maxConcurrent));
    }

    public void acquire() throws InterruptedException {
        permits.acquire();
    }

    public void release() {
        permits.release();
    }
}
