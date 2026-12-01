package com.dipali.fd.api;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.dipali.fd.api.dto.CreateDepositRequest;
import com.dipali.fd.api.dto.DepositResponse;
import com.dipali.fd.logging.RequestLogFilter;
import com.dipali.fd.service.DepositResult;
import com.dipali.fd.service.DepositService;

import jakarta.servlet.http.HttpServletRequest;

@RestController
@RequestMapping("/v1/deposits")
public class DepositController {

    private final DepositService depositService;
    private final DepositRequestValidator validator;

    public DepositController(DepositService depositService, DepositRequestValidator validator) {
        this.depositService = depositService;
        this.validator = validator;
    }

    @PostMapping
    public ResponseEntity<DepositResponse> create(
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @RequestHeader(value = "X-Client-Id", required = false) String clientId,
            @RequestBody(required = false) CreateDepositRequest body,
            HttpServletRequest request) {

        validator.validate(clientId, idempotencyKey, body);
        DepositResult result = depositService.createDeposit(clientId, idempotencyKey, body);
        RequestLogFilter.record(request, result.body().transactionRef(), result.body().status().name());
        return ResponseEntity.status(result.httpStatus()).body(result.body());
    }

    @GetMapping("/{transactionRef}")
    public DepositResponse get(@PathVariable String transactionRef, HttpServletRequest request) {
        DepositResponse response = depositService.getDeposit(transactionRef);
        RequestLogFilter.record(request, response.transactionRef(), response.status().name());
        return response;
    }
}
