package com.amywhere.exchangerate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.core.io.ClassPathResource;

class CbarClientTest {

    @Test
    void readsCurrenciesPerSingleUnitAndSkipsMetals() throws IOException {
        byte[] xml = new ClassPathResource("cbar/rates.xml").getContentAsByteArray();

        assertThat(CbarClient.parse(xml))
                .containsExactlyInAnyOrderEntriesOf(
                        Map.of("USD", new BigDecimal("1.70000000"), "JPY", new BigDecimal("0.01050000")));
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "<html>Maintenance</html>",
        "not xml",
        "<!DOCTYPE x [<!ENTITY e SYSTEM \"file:///etc/passwd\">]><ValCurs>&e;</ValCurs>"
    })
    void rejectsAnythingElse(String body) {
        assertThatIllegalStateException()
                .isThrownBy(() -> CbarClient.parse(body.getBytes(StandardCharsets.UTF_8)));
    }
}
