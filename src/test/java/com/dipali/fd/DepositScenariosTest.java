package com.dipali.fd;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.RestClient;

import com.dipali.fd.connector.BankCircuitBreaker;
import com.dipali.fd.fakebank.FakeBankStore;

/**
 * The 11 required scenarios, run against the real app on a fixed port.
 * The fake bank's call counters prove when the bank was (or wasn't) called.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.DEFINED_PORT, properties = "server.port=18080")
@ExtendWith(OutputCaptureExtension.class)
class DepositScenariosTest {

    private static final String ACCOUNT = "501234567890";

    private final RestClient client = RestClient.builder()
            .baseUrl("http://localhost:18080")
            .defaultStatusHandler(HttpStatusCode::isError, (request, response) -> { })
            .build();

    @Autowired
    private FakeBankStore bank;

    @Autowired
    private BankCircuitBreaker circuitBreaker;

    @BeforeEach
    void freshStart() {
        bank.reset();
        circuitBreaker.reset();
    }

    @Test
    void scenario1_validRequestSucceeds() {
        ResponseEntity<Map> response = create("s1-key", 25000);

        assertThat(response.getStatusCode().value()).isEqualTo(200);
        assertThat(response.getBody())
                .containsEntry("status", "SUCCESS")
                .containsEntry("maskedSourceAccount", "XXXXXXXX7890")
                .containsEntry("reasonCode", null);
        assertThat((String) response.getBody().get("fdAccountNumber")).startsWith("FD");
        assertThat((String) response.getBody().get("transactionRef")).hasSize(20);
    }

    @Test
    void scenario2_sameKeyAgainReturnsSameResultWithoutSecondCreate() {
        ResponseEntity<Map> first = create("s2-key", 25000);
        ResponseEntity<Map> second = create("s2-key", 25000);

        assertThat(second.getStatusCode().value()).isEqualTo(200);
        assertThat(second.getBody()).isEqualTo(first.getBody());
        assertThat(bank.createCalls()).isEqualTo(1);
    }

    @Test
    void scenario3_insufficientFundsFailsAndRetryReturnsSameResult() {
        ResponseEntity<Map> first = create("s3-key", 13);
        ResponseEntity<Map> retry = create("s3-key", 13);

        assertThat(first.getStatusCode().value()).isEqualTo(200);
        assertThat(first.getBody())
                .containsEntry("status", "FAILED")
                .containsEntry("reasonCode", "INSUFFICIENT_FUNDS");
        assertThat(retry.getStatusCode().value()).isEqualTo(200);
        assertThat(retry.getBody()).isEqualTo(first.getBody());
        assertThat(bank.createCalls()).isEqualTo(1);
    }

    @Test
    void scenario4and5_slowBankGivesPendingThenRetryFindsSuccess() {
        // Scenario 4: the bank saves the FD but answers after 5 s; we give up after 2 s.
        ResponseEntity<Map> pending = create("s4-key", 999);

        assertThat(pending.getStatusCode().value()).isEqualTo(202);
        assertThat(pending.getBody()).containsEntry("status", "PENDING");
        String ref = (String) pending.getBody().get("transactionRef");
        assertThat(ref).hasSize(20);

        // Scenario 5: retry with the same key. Found through the status API, no second create.
        ResponseEntity<Map> retry = create("s4-key", 999);

        assertThat(retry.getStatusCode().value()).isEqualTo(200);
        assertThat(retry.getBody())
                .containsEntry("status", "SUCCESS")
                .containsEntry("transactionRef", ref);
        assertThat(bank.createCalls()).isEqualTo(1); // create was never retried
    }

    @Test
    void scenario6_bankDownGivesSoft503() {
        ResponseEntity<Map> response = create("s6-key", 500);

        assertThat(response.getStatusCode().value()).isEqualTo(503);
        assertThat(response.getBody())
                .containsEntry("reasonCode", "BANK_UNAVAILABLE")
                .containsEntry("rejectType", "SOFT");
    }

    @Test
    void scenario7_fiveFailuresInARowOpenTheCircuit() {
        for (int i = 1; i <= 5; i++) {
            assertThat(create("s7-key-" + i, 500).getStatusCode().value()).isEqualTo(503);
        }
        int createCallsBefore = bank.createCalls();
        int statusCallsBefore = bank.statusCalls();

        ResponseEntity<Map> response = create("s7-key-next", 25000);

        assertThat(response.getStatusCode().value()).isEqualTo(503);
        assertThat(response.getBody())
                .containsEntry("reasonCode", "BANK_UNAVAILABLE")
                .containsEntry("rejectType", "SOFT");
        assertThat(bank.createCalls()).isEqualTo(createCallsBefore); // bank not called at all
        assertThat(bank.statusCalls()).isEqualTo(statusCallsBefore);
        assertThat(circuitBreaker.state()).isEqualTo(BankCircuitBreaker.State.OPEN);
    }

    @Test
    void scenario8_invalidInputGivesFieldErrors() {
        Map<String, Object> body = validBody(25000);
        body.put("tenureMonths", 3);

        ResponseEntity<Map> response = post("s8-key", "novio", body);

        assertThat(response.getStatusCode().value()).isEqualTo(400);
        assertThat(response.getBody()).containsEntry("rejectType", "HARD");
        List<Map<String, Object>> errors = (List<Map<String, Object>>) response.getBody().get("errors");
        assertThat(errors.stream().map(e -> e.get("field")).toList()).containsExactly("tenureMonths");
        assertThat(bank.createCalls()).isZero();
    }

    @Test
    void scenario8b_decimalAmountIsRejected() {
        Map<String, Object> body = validBody(25000);
        body.put("amount", 25000.5);

        ResponseEntity<Map> response = post("s8b-key", "novio", body);

        assertThat(response.getStatusCode().value()).isEqualTo(400);
        List<Map<String, Object>> errors = (List<Map<String, Object>>) response.getBody().get("errors");
        assertThat(errors.stream().map(e -> e.get("field")).toList()).containsExactly("amount");
    }

    @Test
    void scenario9_missingIdempotencyKeyGives400() {
        ResponseEntity<Map> response = post(null, "novio", validBody(25000));

        assertThat(response.getStatusCode().value()).isEqualTo(400);
        List<Map<String, Object>> errors = (List<Map<String, Object>>) response.getBody().get("errors");
        assertThat(errors.stream().map(e -> e.get("field")).toList()).containsExactly("Idempotency-Key");
        assertThat(bank.createCalls()).isZero();
    }

    @Test
    void scenario10_unknownRefGives404() {
        ResponseEntity<Map> response = client.get()
                .uri("/v1/deposits/{ref}", "FD000000000000000000")
                .retrieve()
                .toEntity(Map.class);

        assertThat(response.getStatusCode().value()).isEqualTo(404);
        assertThat(response.getBody()).containsEntry("reasonCode", "NOT_FOUND");
    }

    @Test
    void statusApiReturnsKnownDeposit() {
        String ref = (String) create("get-key", 25000).getBody().get("transactionRef");

        ResponseEntity<Map> response = client.get().uri("/v1/deposits/{ref}", ref).retrieve().toEntity(Map.class);

        assertThat(response.getStatusCode().value()).isEqualTo(200);
        assertThat(response.getBody()).containsEntry("status", "SUCCESS").containsEntry("transactionRef", ref);
    }

    @Test
    void scenario11_logsNeverContainFullAccountNumber(CapturedOutput output) {
        create("s11-ok", 25000);
        create("s11-failed", 13);
        create("s11-down", 500);
        Map<String, Object> invalid = validBody(25000);
        invalid.put("tenureMonths", 3);
        post("s11-invalid", "novio", invalid);

        assertThat(output.getOut()).contains("deposit method=POST ref=FD");
        assertThat(output.getAll()).doesNotContain(ACCOUNT);
    }

    // ---------- helpers ----------

    private ResponseEntity<Map> create(String key, long amount) {
        return post(key, "novio", validBody(amount));
    }

    private ResponseEntity<Map> post(String key, String clientId, Map<String, Object> body) {
        return client.post()
                .uri("/v1/deposits")
                .contentType(MediaType.APPLICATION_JSON)
                .headers(h -> {
                    if (key != null) {
                        h.set("Idempotency-Key", key);
                    }
                    if (clientId != null) {
                        h.set("X-Client-Id", clientId);
                    }
                })
                .body(body)
                .retrieve()
                .toEntity(Map.class);
    }

    private static Map<String, Object> validBody(long amount) {
        Map<String, Object> body = new HashMap<>();
        body.put("customerRef", "CUST-1001");
        body.put("sourceAccount", ACCOUNT);
        body.put("amount", amount);
        body.put("tenureMonths", 12);
        return body;
    }
}
