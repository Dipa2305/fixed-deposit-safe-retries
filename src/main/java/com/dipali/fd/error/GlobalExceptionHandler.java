package com.dipali.fd.error;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import com.dipali.fd.api.dto.ErrorResponse;
import com.dipali.fd.api.dto.ErrorResponse.RejectType;
import com.dipali.fd.api.dto.FieldErrorItem;
import com.dipali.fd.logging.RequestLogFilter;

import jakarta.servlet.http.HttpServletRequest;

/** Turns every error into the single ErrorResponse shape. */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(RequestValidationException.class)
    public ResponseEntity<ErrorResponse> validation(RequestValidationException ex, HttpServletRequest request) {
        return error(request, HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "Request is invalid",
                RejectType.HARD, null, ex.getErrors());
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorResponse> unreadable(HttpMessageNotReadableException ex, HttpServletRequest request) {
        return error(request, HttpStatus.BAD_REQUEST, "INVALID_REQUEST", "Request body is not valid JSON",
                RejectType.HARD, null, List.of());
    }

    @ExceptionHandler(BankUnavailableException.class)
    public ResponseEntity<ErrorResponse> bankUnavailable(BankUnavailableException ex, HttpServletRequest request) {
        return error(request, HttpStatus.SERVICE_UNAVAILABLE, "BANK_UNAVAILABLE", "Bank system is unavailable",
                RejectType.SOFT, ex.getTransactionRef(), List.of());
    }

    @ExceptionHandler(DepositNotFoundException.class)
    public ResponseEntity<ErrorResponse> notFound(DepositNotFoundException ex, HttpServletRequest request) {
        return error(request, HttpStatus.NOT_FOUND, "NOT_FOUND", "No deposit found for this reference",
                RejectType.HARD, ex.getTransactionRef(), List.of());
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> unexpected(Exception ex, HttpServletRequest request) {
        // Only the exception type is logged: messages could contain request data.
        log.error("Unexpected error: {} (cause: {})", ex.getClass().getName(),
                ex.getCause() == null ? "none" : ex.getCause().getClass().getName());
        return error(request, HttpStatus.INTERNAL_SERVER_ERROR, "INTERNAL_ERROR", "Something went wrong",
                RejectType.SOFT, null, List.of());
    }

    private static ResponseEntity<ErrorResponse> error(HttpServletRequest request, HttpStatus status,
            String reasonCode, String message, RejectType rejectType, String transactionRef,
            List<FieldErrorItem> errors) {
        RequestLogFilter.record(request, transactionRef, reasonCode);
        return ResponseEntity.status(status)
                .body(new ErrorResponse(reasonCode, message, rejectType, transactionRef, errors));
    }
}
