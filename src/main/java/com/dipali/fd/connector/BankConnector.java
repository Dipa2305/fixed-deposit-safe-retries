package com.dipali.fd.connector;

import java.net.ConnectException;
import java.net.http.HttpTimeoutException;
import java.util.Optional;

import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import com.dipali.fd.connector.dto.BankFdRequest;
import com.dipali.fd.connector.dto.BankFdResponse;
import com.dipali.fd.error.BankDuplicateException;
import com.dipali.fd.error.BankTimeoutException;
import com.dipali.fd.error.BankUnavailableException;

/**
 * Wraps the two bank APIs and turns HTTP-level problems into clear exceptions.
 *
 *  - Status read: retried once on a connection failure (safe, it's only a read).
 *  - Create: NEVER retried. It moves money.
 *  - 503s and timeouts count as failures for the circuit breaker; a 404 from the status API does not.
 */
@Component
public class BankConnector {

    private static final int MAX_READ_ATTEMPTS = 2; // first try + one retry on connection failure

    private final RestClient bankRestClient;
    private final BankCircuitBreaker circuitBreaker;

    public BankConnector(RestClient bankRestClient, BankCircuitBreaker circuitBreaker) {
        this.bankRestClient = bankRestClient;
        this.circuitBreaker = circuitBreaker;
    }

    /** GET /transactions/{ref}. Empty if the bank has never seen this ref. */
    public Optional<BankFdResponse> findTransaction(String ref) {
        circuitBreaker.checkPermission(ref);
        for (int attempt = 1; ; attempt++) {
            try {
                BankFdResponse response = bankRestClient.get()
                        .uri("/transactions/{ref}", ref)
                        .retrieve()
                        .body(BankFdResponse.class);
                circuitBreaker.recordSuccess();
                return Optional.ofNullable(response);
            } catch (HttpClientErrorException.NotFound e) {
                return Optional.empty(); // normal answer, not a failure
            } catch (HttpStatusCodeException e) {
                circuitBreaker.recordFailure();
                throw new BankUnavailableException(ref);
            } catch (ResourceAccessException e) {
                if (isConnectionFailure(e) && attempt < MAX_READ_ATTEMPTS) {
                    continue; // reads may be retried once on a connection failure
                }
                circuitBreaker.recordFailure();
                throw new BankUnavailableException(ref);
            } catch (RestClientException e) {
                circuitBreaker.recordFailure();
                throw new BankUnavailableException(ref);
            }
        }
    }

    /** POST /fd. Called at most once per request. */
    public BankFdResponse createFd(BankFdRequest request) {
        String ref = request.transactionRef();
        circuitBreaker.checkPermission(ref);
        try {
            BankFdResponse response = bankRestClient.post()
                    .uri("/fd")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(request)
                    .retrieve()
                    .body(BankFdResponse.class);
            circuitBreaker.recordSuccess();
            return response;
        } catch (HttpClientErrorException.Conflict e) {
            throw new BankDuplicateException(ref);
        } catch (HttpStatusCodeException e) {
            circuitBreaker.recordFailure();
            throw new BankUnavailableException(ref);
        } catch (ResourceAccessException e) {
            circuitBreaker.recordFailure();
            if (isConnectionFailure(e)) {
                throw new BankUnavailableException(ref); // never reached the bank: nothing was opened
            }
            // Timeout or broken connection after sending: the FD may exist. Outcome unknown.
            throw new BankTimeoutException(ref);
        } catch (RestClientException e) {
            // Any other client-side problem after sending: we can't be sure, so treat as unknown.
            circuitBreaker.recordFailure();
            throw new BankTimeoutException(ref);
        }
    }

    private static boolean isConnectionFailure(Throwable e) {
        return hasCause(e, ConnectException.class) && !hasCause(e, HttpTimeoutException.class);
    }

    private static boolean hasCause(Throwable e, Class<? extends Throwable> type) {
        for (Throwable t = e; t != null; t = t.getCause()) {
            if (type.isInstance(t)) {
                return true;
            }
        }
        return false;
    }
}
