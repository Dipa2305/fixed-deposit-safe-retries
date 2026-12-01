package com.dipali.fd.connector;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.atomic.AtomicInteger;

import org.springframework.stereotype.Component;

import com.dipali.fd.config.BankProperties;
import com.dipali.fd.error.BankUnavailableException;

/**
 * Opens after N consecutive bank failures (503 or timeout) and rejects calls for a fixed period.
 * A 404 from the status API is not recorded, so it doesn't reset the failure streak.
 * After the open period one more failure reopens it; a success closes it.
 */
@Component
public class BankCircuitBreaker {

    public enum State { CLOSED, OPEN, HALF_OPEN }

    private final int failureThreshold;
    private final Duration openDuration;
    private final Clock clock = Clock.systemUTC();
    private final AtomicInteger consecutiveFailures = new AtomicInteger();
    private volatile Instant openUntil = Instant.MIN;

    public BankCircuitBreaker(BankProperties properties) {
        this.failureThreshold = properties.circuitBreaker().failureThreshold();
        this.openDuration = properties.circuitBreaker().openDuration();
    }

    public void checkPermission(String transactionRef) {
        if (state() == State.OPEN) {
            throw new BankUnavailableException(transactionRef);
        }
    }

    public void recordSuccess() {
        consecutiveFailures.set(0);
        openUntil = Instant.MIN;
    }

    public void recordFailure() {
        if (consecutiveFailures.incrementAndGet() >= failureThreshold) {
            openUntil = clock.instant().plus(openDuration);
        }
    }

    public State state() {
        if (clock.instant().isBefore(openUntil)) {
            return State.OPEN;
        }
        return consecutiveFailures.get() >= failureThreshold ? State.HALF_OPEN : State.CLOSED;
    }

    public int consecutiveFailures() {
        return consecutiveFailures.get();
    }

    public Instant openUntil() {
        return openUntil;
    }

    public void reset() {
        recordSuccess();
    }
}
