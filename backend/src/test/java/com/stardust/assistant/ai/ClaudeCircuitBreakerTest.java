package com.stardust.assistant.ai;

import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.*;

class ClaudeCircuitBreakerTest {

    @Test
    void creditFailureOpensImmediately() {
        AtomicLong now = new AtomicLong(1_000_000L);
        ClaudeCircuitBreaker breaker = new ClaudeCircuitBreaker(30, 5, now::get);

        assertTrue(breaker.recordFailure(true));
        assertTrue(breaker.isOpen());
        assertFalse(breaker.allowCall());
    }

    @Test
    void fifthFailureOpensAndHalfOpenAllowsOneTrial() {
        AtomicLong now = new AtomicLong(1_000_000L);
        ClaudeCircuitBreaker breaker = new ClaudeCircuitBreaker(30, 5, now::get);

        assertFalse(breaker.recordFailure(false));
        assertFalse(breaker.recordFailure(false));
        assertFalse(breaker.recordFailure(false));
        assertFalse(breaker.recordFailure(false));
        assertTrue(breaker.recordFailure(false));
        assertFalse(breaker.allowCall());

        now.addAndGet(30 * 60_000L);
        assertEquals(ClaudeCircuitBreaker.State.HALF_OPEN, breaker.state());
        assertTrue(breaker.allowCall());
        assertFalse(breaker.allowCall());

        breaker.recordSuccess();
        assertEquals(ClaudeCircuitBreaker.State.CLOSED, breaker.state());
        assertTrue(breaker.allowCall());
    }
}
