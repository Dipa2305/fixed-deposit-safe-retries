package com.dipali.fd.fakebank;

import java.math.BigDecimal;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * A pretend bank. Our service must call it over HTTP, like a real external system.
 *
 * Test triggers by amount:
 *   13  -> 200 FAILED, reason INSUFFICIENT_FUNDS (recorded)
 *   500 -> 503 bank down, nothing recorded
 *   999 -> records SUCCESS first, then waits 5 seconds before answering
 */
@RestController
@RequestMapping("/fake-bank")
public class FakeBankController {

    private static final BigDecimal INSUFFICIENT_FUNDS_AMOUNT = BigDecimal.valueOf(13);
    private static final BigDecimal BANK_DOWN_AMOUNT = BigDecimal.valueOf(500);
    private static final BigDecimal SLOW_AMOUNT = BigDecimal.valueOf(999);
    private static final long SLOW_DELAY_MS = 5_000;

    private final FakeBankStore store;

    public FakeBankController(FakeBankStore store) {
        this.store = store;
    }

    @PostMapping("/fd")
    public ResponseEntity<?> createFd(@RequestBody FakeBankFdRequest request) {
        store.countCreateCall();
        String ref = request.transactionRef();
        BigDecimal amount = request.amount();

        if (is(amount, BANK_DOWN_AMOUNT)) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(Map.of("code", "BANK_DOWN"));
        }
        if (store.exists(ref)) {
            return duplicate();
        }

        FakeBankFdResponse record = is(amount, INSUFFICIENT_FUNDS_AMOUNT)
                ? FakeBankFdResponse.failed(ref, "INSUFFICIENT_FUNDS")
                : FakeBankFdResponse.success(ref, store.nextFdAccountNumber());

        if (!store.saveIfAbsent(record)) {
            return duplicate(); // someone else created it a moment ago
        }
        if (is(amount, SLOW_AMOUNT)) {
            sleepQuietly(SLOW_DELAY_MS); // recorded already, but the answer comes late
        }
        return ResponseEntity.ok(record);
    }

    @GetMapping("/transactions/{transactionRef}")
    public ResponseEntity<?> getTransaction(@PathVariable String transactionRef) {
        store.countStatusCall();
        return store.find(transactionRef)
                .<ResponseEntity<?>>map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("code", "NOT_FOUND")));
    }

    private static ResponseEntity<?> duplicate() {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("code", "DUPLICATE_TRANSACTION"));
    }

    private static boolean is(BigDecimal amount, BigDecimal trigger) {
        return amount != null && amount.compareTo(trigger) == 0;
    }

    private static void sleepQuietly(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
