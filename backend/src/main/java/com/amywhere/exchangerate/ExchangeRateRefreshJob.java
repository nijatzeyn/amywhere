package com.amywhere.exchangerate;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

/** Keeps the exchange_rate table fresh. A failure is logged and the stored rates stay in use. */
@Configuration(proxyBeanMethods = false)
@EnableScheduling
@ConditionalOnProperty("amywhere.exchange-rate-refresh-enabled")
class ExchangeRateRefreshJob {

    private static final Logger log = LoggerFactory.getLogger(ExchangeRateRefreshJob.class);

    private final CbarClient cbar;
    private final ExchangeRateRepository rates;
    private final Clock clock;

    ExchangeRateRefreshJob(CbarClient cbar, ExchangeRateRepository rates, Clock clock) {
        this.cbar = cbar;
        this.rates = rates;
        this.clock = clock;
    }

    @Scheduled(fixedDelay = 6, timeUnit = TimeUnit.HOURS)
    void refresh() {
        LocalDate today = LocalDate.now(clock);
        try {
            List<ExchangeRate> fetched = cbar.fetchAznPerUnit(today).entrySet().stream()
                    .map(rate -> new ExchangeRate(rate.getKey(), today, rate.getValue()))
                    .toList();
            rates.saveAll(fetched);
            log.info("Stored {} exchange rates for {}", fetched.size(), today);
        } catch (RuntimeException e) {
            log.error("Could not refresh exchange rates, keeping the stored ones", e);
        }
    }
}
