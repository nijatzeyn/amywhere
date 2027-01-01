package com.amywhere.place;

import java.math.BigDecimal;

/** Price as the source states it, in the currency paid on the spot. */
public record LocalCost(BigDecimal min, BigDecimal max, String currency) {
}
