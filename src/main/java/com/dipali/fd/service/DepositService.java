package com.dipali.fd.service;

import java.util.Optional;

import org.springframework.stereotype.Service;

import com.dipali.fd.api.dto.CreateDepositRequest;
import com.dipali.fd.api.dto.DepositResponse;
import com.dipali.fd.api.dto.DepositStatus;
import com.dipali.fd.connector.BankConnector;
import com.dipali.fd.connector.dto.BankFdRequest;
import com.dipali.fd.connector.dto.BankFdResponse;
import com.dipali.fd.error.BankDuplicateException;
import com.dipali.fd.error.BankTimeoutException;
import com.dipali.fd.error.DepositNotFoundException;

/**
 * Creates deposits idempotently: checks the bank's status API for the derived ref first
 * and only calls create when the bank has no record of it.
 */
@Service
public class DepositService {

    private static final int OK = 200;
    private static final int ACCEPTED = 202;

    private final BankConnector bankConnector;
    private final TransactionRefGenerator refGenerator;
    private final AccountMasker accountMasker;

    public DepositService(BankConnector bankConnector, TransactionRefGenerator refGenerator,
            AccountMasker accountMasker) {
        this.bankConnector = bankConnector;
        this.refGenerator = refGenerator;
        this.accountMasker = accountMasker;
    }

    public DepositResult createDeposit(String clientId, String idempotencyKey, CreateDepositRequest request) {
        String ref = refGenerator.generate(clientId, idempotencyKey);
        String masked = accountMasker.mask(request.sourceAccount());

        Optional<BankFdResponse> existing = bankConnector.findTransaction(ref);
        if (existing.isPresent()) {
            return new DepositResult(OK, toResponse(existing.get(), masked));
        }

        BankFdRequest bankRequest = new BankFdRequest(ref, request.customerRef(), request.sourceAccount(),
                request.amount(), request.tenureMonths().intValueExact());
        try {
            BankFdResponse created = bankConnector.createFd(bankRequest);
            return new DepositResult(OK, toResponse(created, masked));
        } catch (BankTimeoutException e) {
            return new DepositResult(ACCEPTED, pending(ref, masked));
        } catch (BankDuplicateException e) {
            // concurrent request with the same key created it first
            return bankConnector.findTransaction(ref)
                    .map(found -> new DepositResult(OK, toResponse(found, masked)))
                    .orElseGet(() -> new DepositResult(ACCEPTED, pending(ref, masked)));
        }
    }

    public DepositResponse getDeposit(String transactionRef) {
        // source account isn't known here (no local storage)
        return bankConnector.findTransaction(transactionRef)
                .map(found -> toResponse(found, null))
                .orElseThrow(() -> new DepositNotFoundException(transactionRef));
    }

    private static DepositResponse toResponse(BankFdResponse bank, String maskedAccount) {
        boolean success = "SUCCESS".equals(bank.status());
        return new DepositResponse(
                bank.transactionRef(),
                success ? DepositStatus.SUCCESS : DepositStatus.FAILED,
                bank.fdAccountNumber(),
                success ? null : bank.reason(),
                maskedAccount);
    }

    private static DepositResponse pending(String ref, String maskedAccount) {
        return new DepositResponse(ref, DepositStatus.PENDING, null, null, maskedAccount);
    }
}
