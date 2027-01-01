package com.amywhere.flight;

import com.amywhere.destination.Destination;
import com.amywhere.destination.DestinationService;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

/** Loads the coming months for the main origins, so that suggestions do not wait for the source. */
@Configuration(proxyBeanMethods = false)
@EnableScheduling
@ConditionalOnProperty("amywhere.fare.refresh-enabled")
class FareRefreshJob {

    private static final Logger log = LoggerFactory.getLogger(FareRefreshJob.class);
    private static final int MAX_FAILURES_IN_A_ROW = 5;

    private final FareService fares;
    private final FareStore store;
    private final DestinationService destinations;
    private final FareProperties properties;
    private final Clock clock;

    FareRefreshJob(
            FareService fares,
            FareStore store,
            DestinationService destinations,
            FareProperties properties,
            Clock clock) {
        this.fares = fares;
        this.store = store;
        this.destinations = destinations;
        this.properties = properties;
        this.clock = clock;
    }

    @Scheduled(fixedDelayString = "${amywhere.fare.month-refresh}")
    void refresh() throws InterruptedException {
        LocalDate today = LocalDate.now(clock);
        store.deletePast(today);
        int loaded = 0;
        int failuresInARow = 0;
        for (String origin : properties.refreshOrigins()) {
            for (Destination city : destinations.findAll()) {
                String destination = city.getIata();
                if (origin.equals(destination)) {
                    continue;
                }
                for (int i = 0; i < properties.refreshMonths(); i++) {
                    YearMonth month = YearMonth.from(today).plusMonths(i);
                    // A trip of up to 30 days returns in the same month or the next one.
                    for (YearMonth returning : new YearMonth[] {month, month.plusMonths(1)}) {
                        try {
                            fares.refreshMonth(new Route(origin, destination), new MonthPair(month, returning));
                            loaded++;
                            failuresInARow = 0;
                        } catch (RuntimeException e) {
                            log.warn("Could not load {}-{} {}: {}", origin, destination, month, e.toString());
                            if (++failuresInARow == MAX_FAILURES_IN_A_ROW) {
                                log.error("Fare refresh stopped after {} months, will retry next time", loaded);
                                return;
                            }
                        }
                        Thread.sleep(properties.refreshPause());
                    }
                }
            }
        }
        log.info("Fare refresh loaded {} months", loaded);
    }
}
