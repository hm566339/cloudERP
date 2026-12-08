package com.mark2.hrms.common.logging;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class LogMaskerTest {

    @Test
    void masksSensitiveTokensPanAndSecrets() {
        String raw = "Authorization=Bearer eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxMjMifQ.sig123 pan=ABCDE1234F standalone=XYZPQ9876K bankAccount=123456789012 apiKey=secret-key-99";
        String masked = LogMasker.mask(raw);

        assertThat(masked).doesNotContain("eyJhbGciOiJIUzI1NiJ9");
        assertThat(masked).doesNotContain("ABCDE1234F");
        assertThat(masked).doesNotContain("XYZPQ9876K");
        assertThat(masked).doesNotContain("123456789012");
        assertThat(masked).doesNotContain("secret-key-99");
        assertThat(masked).contains("*****9876*");
        assertThat(masked).contains("***MASKED***");
    }
}
