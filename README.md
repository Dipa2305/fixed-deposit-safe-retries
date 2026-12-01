# Fixed Deposit Creation with Safe Retries

A Spring Boot service that opens fixed deposits (FDs) through a bank API safely:

- **no duplicate FDs** when a request is retried,
- **no lost results** when the bank is slow and we time out,
- **no customer data in logs** (account numbers are masked to the last 4 digits).

A small **fake bank** runs inside the same app under `/fake-bank`. The service always calls it over HTTP, like a real external bank.

## Tech

Java 21, Spring Boot 4.0, Maven, JUnit 5. No database; the service is stateless.

## How to run

```bash
# Windows
.\mvnw spring-boot:run
# macOS / Linux
./mvnw spring-boot:run
```

The app starts on `http://localhost:8080`.

Run all tests (the 11 required scenarios plus unit tests):

```bash
.\mvnw test        # Windows
./mvnw test        # macOS / Linux
```

## How it works

```
Customer app ──► DepositController ──► DepositService ──► BankConnector ──► RestClient ──HTTP──► Fake bank
                 (validation)          (safe-retry logic)  (errors, breaker)   (2 s timeout)       (/fake-bank)
```

1. **Deterministic reference.** `transactionRef = "FD" + first 18 hex chars of UUID.nameUUIDFromBytes(X-Client-Id + ":" + Idempotency-Key)`.
   The same caller + key always produces the same 20-character ref, so the service needs to store nothing.
2. **Check first, then create.** Every request (first try or retry) first calls the bank's status API for that ref.
   - Found → return the bank's result. Create is **not** called.
   - Not found → call create **once**. Create is never retried automatically, because it moves money.
3. **Timeouts.** The bank is called with a 2-second read timeout (from configuration).
   If create times out, the service answers **202 PENDING** with the ref. A retry with the same key then finds the FD through the status API.
4. **Circuit breaker.** After 5 failed bank calls in a row (503 or timeout), the service stops calling the bank for 30 seconds and answers **503 BANK_UNAVAILABLE (SOFT)** immediately.
5. **Logging.** One line per request with ref, outcome, HTTP status and time taken. No request bodies, no full account numbers.

### Project layout

| Package | Contents |
|---|---|
| `api` | `DepositController`, `DepositRequestValidator`, request/response DTOs |
| `service` | `DepositService` (safe-retry logic), `TransactionRefGenerator`, `AccountMasker` |
| `connector` | `BankConnector` (wraps bank calls), `BankCircuitBreaker`, Actuator endpoint |
| `config` | `BankProperties`, `DepositProperties`, `BankClientConfig` (RestClient with timeouts) |
| `error` | Exceptions and `GlobalExceptionHandler` (single error shape) |
| `logging` | `RequestLogFilter` (one log line per request) |
| `fakebank` | The fake bank: `FakeBankController`, `FakeBankStore` |

Configuration is in `src/main/resources/application.yml` (bank URL, timeouts, breaker settings, minimum amount).

## Sample calls

### Scenario 1: valid request

```bash
curl -i -X POST http://localhost:8080/v1/deposits \
  -H "Content-Type: application/json" \
  -H "Idempotency-Key: order-001" \
  -H "X-Client-Id: novio" \
  -d '{"customerRef":"CUST-1001","sourceAccount":"501234567890","amount":25000,"tenureMonths":12}'
```

```
HTTP/1.1 200
{"transactionRef":"FD…","status":"SUCCESS","fdAccountNumber":"FD9000000001","reasonCode":null,"maskedSourceAccount":"XXXXXXXX7890"}
```

### Scenario 4: slow bank (amount 999)

```bash
curl -i -X POST http://localhost:8080/v1/deposits \
  -H "Content-Type: application/json" \
  -H "Idempotency-Key: order-999" \
  -H "X-Client-Id: novio" \
  -d '{"customerRef":"CUST-1001","sourceAccount":"501234567890","amount":999,"tenureMonths":12}'
```

```
HTTP/1.1 202
{"transactionRef":"FD…","status":"PENDING","fdAccountNumber":null,"reasonCode":null,"maskedSourceAccount":"XXXXXXXX7890"}
```

### Scenario 5: retry of scenario 4 with the same key

Run the **same** command as scenario 4 again (same `Idempotency-Key: order-999`):

```
HTTP/1.1 200
{"transactionRef":"FD…(same ref)","status":"SUCCESS","fdAccountNumber":"FD9000000002","reasonCode":null,"maskedSourceAccount":"XXXXXXXX7890"}
```

The service found the FD through the bank's status API and did not call create again.

### Other useful calls

```bash
# Status of a deposit
curl -i http://localhost:8080/v1/deposits/<transactionRef>

# Circuit breaker state (bonus)
curl http://localhost:8080/actuator/bankcircuit
```
### Postman

Import `postman/fd-safe-retries.postman_collection.json` and run it with the Collection Runner (app running on port 8080). Every scenario has automatic checks.


## Scenarios covered by tests

All in `DepositScenariosTest`:

| # | Scenario | Result |
|---|---|---|
| 1 | Valid request, amount 25000 | 200 SUCCESS, FD number, masked account |
| 2 | Same request again, same key | 200, same result, create called once |
| 3 | Amount 13 | 200 FAILED, INSUFFICIENT_FUNDS; retry gives the same result |
| 4 | Amount 999 (slow bank) | 202 PENDING with transactionRef |
| 5 | Retry of 4 with same key | 200 SUCCESS via status API, create called once |
| 6 | Amount 500 (bank down) | 503 BANK_UNAVAILABLE, SOFT |
| 7 | Bank down 5 times in a row | Next request 503 immediately, bank not called |
| 8 | Invalid input (tenureMonths 3), decimal amount | 400, field errors, HARD |
| 9 | Missing Idempotency-Key | 400 |
| 10 | GET unknown ref | 404 |
| 11 | All of the above | Logs never contain the full account number |

## Assumptions and decisions

- **Spring Boot 4.0.** The assignment asks for Spring Boot 3 or later; Spring Initializr now offers 4.x.
- **Whole-number amounts.** `amount` and `tenureMonths` are read as `BigDecimal`, so `25000.5` is rejected with a field error instead of being silently rounded.
- **One error per field.** Validation is done in `DepositRequestValidator` so each field (and each required header) reports at most one error. Error messages never include the submitted values.
- **Circuit breaker counting.** Only 503s and timeouts count as failures. A 404 from the status API is a normal answer and is **neither** a success nor a failure. Every request starts with a status check that usually returns 404, so counting it as a success would reset the streak on every request and the breaker could never open. This is why a small custom breaker is used instead of Resilience4j. After 30 s calls are allowed again; while the streak is still at the threshold, one more failure reopens the breaker immediately and one success closes it.
- **Timeouts during the status check** (before create) give 503 BANK_UNAVAILABLE (SOFT), since nothing was created yet.
- **Connection refused on create** gives 503 (the request never reached the bank). A timeout or broken connection *after* sending gives 202 PENDING, because the FD may exist.
- **Status reads are retried once** on a connection failure. Create is never retried (scenario 4/5 test asserts the bank's create was called exactly once).
- **409 DUPLICATE from create** (another request with the same key won the race) → the service asks the status API and returns what the bank has.
- **Same key, different body.** The ref depends only on client id + key, so a retry with a changed body returns the original FD's result. The service stores nothing to compare against.
- **`maskedSourceAccount` on GET** is `null`: the service is stateless and the bank's status response has no source account.
- **Fake bank** keeps records in memory and resets on restart.

## Two identical requests at exactly the same time

Both requests compute the same ref, both see 404 from the status API, and both call create. The bank accepts the first and returns **409 DUPLICATE_TRANSACTION** for the second, so **no duplicate FD is opened** (the bank's uniqueness on transactionRef is the real guarantee). The second request then asks the status API and returns the bank's result. With the slow bank (999) the second request could see PENDING briefly.

To make this cleaner in production:

- a short-lived lock per ref (for example Redis `SET NX` with a TTL) so only one request calls create while the other waits and reads the status, or
- a bank-side idempotent create that returns the original result instead of 409.
