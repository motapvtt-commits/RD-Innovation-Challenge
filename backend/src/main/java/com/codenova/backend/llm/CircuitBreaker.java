package com.codenova.backend.llm;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

/**
 * Opens after {@code threshold} consecutive transport failures, rejecting calls for {@code cooldown}.
 * After the cooldown it lets calls through again; one more failure re-opens it, one success closes it.
 */
public class CircuitBreaker {

    private final int threshold;
    private final Duration cooldown;
    private final Clock clock;

    private int consecutiveFailures;
    private Instant openedAt;

    public CircuitBreaker(int threshold, Duration cooldown, Clock clock) {
        this.threshold = threshold;
        this.cooldown = cooldown;
        this.clock = clock;
    }

    public synchronized boolean allowRequest() {
        return openedAt == null || !clock.instant().isBefore(openedAt.plus(cooldown));
    }

    public synchronized void recordSuccess() {
        consecutiveFailures = 0;
        openedAt = null;
    }

    public synchronized void recordFailure() {
        consecutiveFailures++;
        if (consecutiveFailures >= threshold) {
            openedAt = clock.instant();
        }
    }
}
