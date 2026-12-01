package com.dipali.fd;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import com.dipali.fd.service.AccountMasker;

class AccountMaskerTest {

    private final AccountMasker masker = new AccountMasker();

    @Test
    void keepsOnlyLastFourDigits() {
        assertThat(masker.mask("501234567890")).isEqualTo("XXXXXXXX7890");
    }

    @Test
    void handlesShortAndMissingValues() {
        assertThat(masker.mask("1234")).isEqualTo("XXXX");
        assertThat(masker.mask(null)).isNull();
    }
}
