package com.dipali.fd.api;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

import org.springframework.stereotype.Component;

import com.dipali.fd.api.dto.CreateDepositRequest;
import com.dipali.fd.api.dto.FieldErrorItem;
import com.dipali.fd.config.DepositProperties;
import com.dipali.fd.error.RequestValidationException;

/**
 * Checks headers and body. Reports at most one error per field, and never echoes
 * the submitted values (so account numbers can't leak through error messages).
 */
@Component
public class DepositRequestValidator {

    private static final Pattern ACCOUNT_PATTERN = Pattern.compile("\\d{9,18}");
    private static final int MIN_TENURE = 6;
    private static final int MAX_TENURE = 60;

    private final DepositProperties properties;

    public DepositRequestValidator(DepositProperties properties) {
        this.properties = properties;
    }

    public void validate(String clientId, String idempotencyKey, CreateDepositRequest body) {
        List<FieldErrorItem> errors = new ArrayList<>();

        if (isBlank(idempotencyKey)) {
            errors.add(new FieldErrorItem("Idempotency-Key", "header is required"));
        }
        if (isBlank(clientId)) {
            errors.add(new FieldErrorItem("X-Client-Id", "header is required"));
        }

        CreateDepositRequest b = body != null ? body : new CreateDepositRequest(null, null, null, null);

        if (isBlank(b.customerRef())) {
            errors.add(new FieldErrorItem("customerRef", "is required"));
        }
        if (b.sourceAccount() == null || !ACCOUNT_PATTERN.matcher(b.sourceAccount()).matches()) {
            errors.add(new FieldErrorItem("sourceAccount", "must be 9 to 18 digits"));
        }

        BigDecimal min = properties.minAmount();
        if (b.amount() == null || !isWholeNumber(b.amount())) {
            errors.add(new FieldErrorItem("amount", "must be a whole number"));
        } else if (b.amount().compareTo(min) < 0) {
            errors.add(new FieldErrorItem("amount", "must be at least " + min.toPlainString()));
        }

        if (b.tenureMonths() == null || !isWholeNumber(b.tenureMonths())
                || b.tenureMonths().compareTo(BigDecimal.valueOf(MIN_TENURE)) < 0
                || b.tenureMonths().compareTo(BigDecimal.valueOf(MAX_TENURE)) > 0) {
            errors.add(new FieldErrorItem("tenureMonths", "must be a whole number between 6 and 60"));
        }

        if (!errors.isEmpty()) {
            throw new RequestValidationException(errors);
        }
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private static boolean isWholeNumber(BigDecimal value) {
        return value.stripTrailingZeros().scale() <= 0;
    }
}
