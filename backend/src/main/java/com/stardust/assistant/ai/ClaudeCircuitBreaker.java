package com.stardust.assistant.ai;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.function.LongSupplier;

/**
 * In-memory breaker. OPEN skips Anthropic calls. After the open window, one HALF_OPEN trial is allowed.
 */
@Component
public class ClaudeCircuitBreaker {

    public enum State { CLOSED, OPEN, HALF_OPEN }

    private final long openMillis;
    private final int failureThreshold;
    private final LongSupplier clock;

    private State state = State.CLOSED;
    private int consecutiveFailures;
    private long openUntilEpochMs;
    private boolean halfOpenTrialInFlight;

    @Autowired
    public ClaudeCircuitBreaker(
        @Value("${claude.api.breaker-open-minutes:30}") int openMinutes,
        @Value("${claude.api.breaker-failure-threshold:5}") int failureThreshold
    ) {
        this(openMinutes, failureThreshold, System::currentTimeMillis);
    }

    ClaudeCircuitBreaker(int openMinutes, int failureThreshold, LongSupplier clock) {
        this.openMillis = Math.max(1, openMinutes) * 60_000L;
        this.failureThreshold = Math.max(1, failureThreshold);
        this.clock = clock;
    }

    public synchronized boolean allowCall() {
        long now = clock.getAsLong();
        if (state == State.OPEN) {
            if (now < openUntilEpochMs) {
                return false;
            }
            state = State.HALF_OPEN;
            halfOpenTrialInFlight = false;
        }
        if (state == State.HALF_OPEN) {
            if (halfOpenTrialInFlight) {
                return false;
            }
            halfOpenTrialInFlight = true;
            return true;
        }
        return true;
    }

    public synchronized void recordSuccess() {
        consecutiveFailures = 0;
        halfOpenTrialInFlight = false;
        state = State.CLOSED;
    }

    /** @return true when this call newly opened the breaker */
    public synchronized boolean recordFailure(boolean creditExhausted) {
        halfOpenTrialInFlight = false;
        consecutiveFailures++;
        if (creditExhausted || consecutiveFailures >= failureThreshold) {
            boolean newlyOpened = state != State.OPEN;
            state = State.OPEN;
            openUntilEpochMs = clock.getAsLong() + openMillis;
            consecutiveFailures = 0;
            return newlyOpened;
        }
        return false;
    }

    public synchronized void forceOpen() {
        state = State.OPEN;
        openUntilEpochMs = clock.getAsLong() + openMillis;
        consecutiveFailures = 0;
        halfOpenTrialInFlight = false;
    }

    public synchronized boolean isOpen() {
        return state == State.OPEN && clock.getAsLong() < openUntilEpochMs;
    }

    public synchronized State state() {
        if (state == State.OPEN && clock.getAsLong() >= openUntilEpochMs) {
            return State.HALF_OPEN;
        }
        return state;
    }
}
