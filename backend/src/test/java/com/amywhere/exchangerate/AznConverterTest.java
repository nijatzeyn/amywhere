package com.amywhere.exchangerate;

import static org.assertj.core.api.Assertions.assertThat;

import com.amywhere.common.MoneyRange;
import java.math.BigDecimal;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class AznConverterTest {

    private final AznConverter converter =
            new AznConverter(Map.of("EUR", new BigDecimal("2"), "UZS", new BigDecimal("0.00014")));

    @ParameterizedTest
    @CsvSource({
        "10,12.25,EUR,20,25",     // 24.5 rounds up
        "2500,3000,UZS,1,1",      // 0.35 AZN must not become free
        "0,2,EUR,0,4",
        "7,9,AZN,7,9"
    })
    void convertsToWholeManats(BigDecimal min, BigDecimal max, String currency, long expectedMin, long expectedMax) {
        assertThat(converter.convert(min, max, currency)).contains(MoneyRange.azn(expectedMin, expectedMax));
    }

    @Test
    void knowsThatFreeIsFreeWithoutARate() {
        assertThat(converter.convert(BigDecimal.ZERO, BigDecimal.ZERO, "JPY")).contains(MoneyRange.azn(0, 0));
    }

    @Test
    void returnsNothingWithoutARate() {
        assertThat(converter.convert(BigDecimal.ONE, BigDecimal.TEN, "JPY")).isEmpty();
    }
}
