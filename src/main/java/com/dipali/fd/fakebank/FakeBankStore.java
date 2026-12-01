package com.dipali.fd.fakebank;

import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

import org.springframework.stereotype.Component;

/**
 * The fake bank's memory: every transactionRef it has processed, plus call counters
 * so tests can prove how often the bank was called.
 */
@Component
public class FakeBankStore {

    private final ConcurrentMap<String, FakeBankFdResponse> records = new ConcurrentHashMap<>();
    private final AtomicLong nextFdNumber = new AtomicLong(9_000_000_001L);
    private final AtomicInteger createCalls = new AtomicInteger();
    private final AtomicInteger statusCalls = new AtomicInteger();

    /** Saves the record only if this ref is new. Returns false if the ref already exists. */
    public boolean saveIfAbsent(FakeBankFdResponse record) {
        return records.putIfAbsent(record.transactionRef(), record) == null;
    }

    public Optional<FakeBankFdResponse> find(String transactionRef) {
        return Optional.ofNullable(records.get(transactionRef));
    }

    public boolean exists(String transactionRef) {
        return records.containsKey(transactionRef);
    }

    public String nextFdAccountNumber() {
        return "FD" + nextFdNumber.getAndIncrement();
    }

    public void countCreateCall() {
        createCalls.incrementAndGet();
    }

    public void countStatusCall() {
        statusCalls.incrementAndGet();
    }

    public int createCalls() {
        return createCalls.get();
    }

    public int statusCalls() {
        return statusCalls.get();
    }

    /** Used by tests to start each scenario with an empty bank. */
    public void reset() {
        records.clear();
        createCalls.set(0);
        statusCalls.set(0);
    }
}
