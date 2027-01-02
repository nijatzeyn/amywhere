package com.amywhere.origin;

import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

/** Loads the city list once a week. A failure is logged and the stored list stays in use. */
@Configuration(proxyBeanMethods = false)
@EnableScheduling
@ConditionalOnProperty("amywhere.origin-refresh-enabled")
class OriginRefreshJob {

    private static final Logger log = LoggerFactory.getLogger(OriginRefreshJob.class);
    private static final Duration MAX_AGE = Duration.ofDays(7);
    /** The source knows thousands of cities. Far fewer means a broken answer. */
    private static final int MIN_CITIES = 1000;

    private final CityListClient client;
    private final OriginStore store;
    private final Clock clock;

    OriginRefreshJob(CityListClient client, OriginStore store, Clock clock) {
        this.client = client;
        this.store = store;
        this.clock = clock;
    }

    @Scheduled(fixedDelay = 6, timeUnit = TimeUnit.HOURS)
    void refresh() {
        if (store.lastRefresh().filter(last -> last.plus(MAX_AGE).isAfter(clock.instant())).isPresent()) {
            return;
        }
        try {
            List<OriginCity> cities = client.fetch();
            if (cities.size() < MIN_CITIES) {
                log.error("The city list has only {} cities, keeping the stored one", cities.size());
                return;
            }
            store.replaceAll(cities, clock.instant());
            log.info("Stored {} origin cities", cities.size());
        } catch (RuntimeException e) {
            log.error("Could not refresh the city list, keeping the stored one", e);
        }
    }
}
