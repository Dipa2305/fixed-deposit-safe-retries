package com.dipali.fd;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import com.dipali.fd.service.TransactionRefGenerator;

class TransactionRefGeneratorTest {

    private final TransactionRefGenerator generator = new TransactionRefGenerator();

    @Test
    void refIsTwentyCharactersStartingWithFd() {
        String ref = generator.generate("novio", "order-001");
        assertThat(ref).hasSize(20).startsWith("FD").matches("FD[0-9a-f]{18}");
    }

    @Test
    void sameClientAndKeyAlwaysGiveSameRef() {
        assertThat(generator.generate("novio", "order-001")).isEqualTo(generator.generate("novio", "order-001"));
    }

    @Test
    void differentClientOrKeyGiveDifferentRef() {
        String ref = generator.generate("novio", "order-001");
        assertThat(generator.generate("other", "order-001")).isNotEqualTo(ref);
        assertThat(generator.generate("novio", "order-002")).isNotEqualTo(ref);
    }
}
