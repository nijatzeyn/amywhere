package com.amywhere.exchangerate;

import com.amywhere.common.AmywhereProperties;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;

@Service
public class ExchangeRateService {

    private final ExchangeRateRepository rates;
    private final AmywhereProperties properties;
    private final Clock clock;

    ExchangeRateService(ExchangeRateRepository rates, AmywhereProperties properties, Clock clock) {
        this.rates = rates;
        this.properties = properties;
        this.clock = clock;
    }

    /** Uses the newest rate of each currency, ignoring rates older than the configured limit. */
    public AznConverter currentConverter() {
        LocalDate today = LocalDate.now(clock);
        Map<String, BigDecimal> newest =
                rates.findNewestFirst(today.minusDays(properties.exchangeRateMaxAgeDays()), today).stream()
                        .collect(Collectors.toMap(
                                ExchangeRate::getCurrency, ExchangeRate::getAznPerUnit, (newer, older) -> newer));
        return new AznConverter(newest);
    }
}
