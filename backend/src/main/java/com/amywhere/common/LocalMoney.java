package com.amywhere.common;

import java.math.BigDecimal;

/** Amount as the source states it, in its own currency. */
public record LocalMoney(BigDecimal amount, String currency) {
}
