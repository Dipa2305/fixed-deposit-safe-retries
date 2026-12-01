package com.dipali.fd.service;

import com.dipali.fd.api.dto.DepositResponse;

/** A deposit response plus the HTTP status it should be sent with (200 or 202). */
public record DepositResult(int httpStatus, DepositResponse body) {
}
