package com.dipali.fd.connector;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.atomic.AtomicInteger;

import org.springframework.stereotype.Component;

import com.dipali.fd.config.BankProperties;
import com.dipali.fd.error.BankUnavailableException;

/**
 * Stops calling the bank after N failed calls in a row (503 or timeout), for a set time.
 *
 * Why a small custom breaker instead of Resilience4j: every request first asks the status API,
 * which normally answers 404. That 404 must not count as a "success", or the failure streak would
 * reset on every request and the breaker would never open. Here a 404 is simply not recorded.
 *
 * After the open period, calls are allowed again. While the streak is still at the threshold
 * (half-open), one more failure opens it again immediately; one success closes it.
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

    /** Throws right away, without calling the bank, while the breaker is open. */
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

    /** Used by tests to start each scenario with a closed breaker. */
    public void reset() {
        recordSuccess();
    }
}
