package com.dipali.fd.connector;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.boot.actuate.endpoint.annotation.Endpoint;
import org.springframework.boot.actuate.endpoint.annotation.ReadOperation;
import org.springframework.stereotype.Component;

/** Shows the circuit breaker state at GET /actuator/bankcircuit. */
@Component
@Endpoint(id = "bankcircuit")
public class BankCircuitEndpoint {

    private final BankCircuitBreaker breaker;

    public BankCircuitEndpoint(BankCircuitBreaker breaker) {
        this.breaker = breaker;
    }

    @ReadOperation
    public Map<String, Object> state() {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("state", breaker.state().name());
        body.put("consecutiveFailures", breaker.consecutiveFailures());
        body.put("openUntil", breaker.state() == BankCircuitBreaker.State.OPEN ? breaker.openUntil().toString() : null);
        return body;
    }
}
