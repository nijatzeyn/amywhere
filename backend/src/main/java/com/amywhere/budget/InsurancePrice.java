package com.amywhere.budget;

import com.amywhere.content.Source;
import java.math.BigDecimal;

/** Price of one seller for a policy of up to {@code maxDays} days. */
record InsurancePrice(int maxDays, BigDecimal amount, String currency, Source source) {
}
