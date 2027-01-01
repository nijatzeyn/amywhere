package com.amywhere.exchangerate;

import com.amywhere.common.MoneyRange;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Map;
import java.util.Optional;

/** Converts amounts to whole manats with one fixed set of rates. */
public class AznConverter {

    private final Map<String, BigDecimal> aznPerUnit;

    AznConverter(Map<String, BigDecimal> aznPerUnit) {
        this.aznPerUnit = aznPerUnit;
    }

    /** Empty when there is no recent rate. Zero needs no rate: free is free in any currency. */
    public Optional<MoneyRange> convert(BigDecimal min, BigDecimal max, String currency) {
        if (max.signum() == 0) {
            return Optional.of(MoneyRange.azn(0, 0));
        }
        BigDecimal rate = "AZN".equals(currency) ? BigDecimal.ONE : aznPerUnit.get(currency);
        return Optional.ofNullable(rate)
                .map(r -> MoneyRange.azn(toWholeManats(min.multiply(r)), toWholeManats(max.multiply(r))));
    }

    /** A small fee must not be rounded to 0, because 0 means free. */
    private static long toWholeManats(BigDecimal amount) {
        long rounded = amount.setScale(0, RoundingMode.HALF_UP).longValueExact();
        return rounded == 0 && amount.signum() > 0 ? 1 : rounded;
    }
}
