package com.dipali.fd.fakebank;

import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

import org.springframework.stereotype.Component;

/** In-memory records of the fake bank, plus call counters used by tests. */
@Component
public class FakeBankStore {

    private final ConcurrentMap<String, FakeBankFdResponse> records = new ConcurrentHashMap<>();
    private final AtomicLong nextFdNumber = new AtomicLong(9_000_000_001L);
    private final AtomicInteger createCalls = new AtomicInteger();
    private final AtomicInteger statusCalls = new AtomicInteger();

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

    public void reset() {
        records.clear();
        createCalls.set(0);
        statusCalls.set(0);
    }
}
