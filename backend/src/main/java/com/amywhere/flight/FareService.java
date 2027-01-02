package com.amywhere.flight;

import com.amywhere.common.TripDates;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;

/** Fares from the source, kept in the database and, for exact dates, briefly in memory. */
@Service
public class FareService {

    private record ExactKey(Route route, TripDates trip) {
    }

    private final TravelpayoutsClient source;
    private final FareStore store;
    private final FareProperties properties;
    private final Clock clock;
    private final Cache<ExactKey, Optional<Fare>> confirmed;

    FareService(TravelpayoutsClient source, FareStore store, FareProperties properties, Clock clock) {
        this.source = source;
        this.store = store;
        this.properties = properties;
        this.clock = clock;
        this.confirmed = Caffeine.newBuilder()
                .expireAfterWrite(properties.confirmedFor())
                .maximumSize(50_000)
                .build();
    }

    /**
     * Cheapest fare for the exact dates; empty means the source has none. Failures are not cached.
     *
     * @throws FareSourceException if the source did not answer
     */
    public Optional<Fare> findConfirmed(Route route, TripDates trip) {
        return confirmed.get(new ExactKey(route, trip), key -> {
            Optional<Fare> cheapest = source.findByDates(route, trip.departOn(), trip.returnOn()).stream()
                    .filter(fare -> !fare.foundAt().isBefore(oldestFoundAt()))
                    .min(Comparator.comparingLong(Fare::priceAzn));
            store.replaceExact(route, trip, cheapest, clock.instant());
            return cheapest;
        });
    }

    /** Last known fare for the exact dates, for when the source is down. */
    public Optional<Fare> findStored(Route route, TripDates trip) {
        return store.find(route, trip, oldestFoundAt());
    }

    /** Cities whose fares are collected in advance. */
    public List<String> mainOrigins() {
        return properties.refreshOrigins();
    }

    /** Cheapest first. Not confirmed yet: check a fare with {@link #findConfirmed} before showing it. */
    public List<Fare> findCandidates(Route route, LocalDate from, LocalDate to, int nights) {
        return store.findByLength(route, from, to, nights, oldestFoundAt());
    }

    boolean isFresh(Route route, MonthPair months) {
        return store.isFresh(route, months, lastRefreshLimit());
    }

    void refreshMonth(Route route, MonthPair months) {
        store.replaceMonth(route, months, source.findByMonths(route, months), clock.instant(), lastRefreshLimit());
    }

    private Instant lastRefreshLimit() {
        return clock.instant().minus(properties.monthRefresh());
    }

    private LocalDate oldestFoundAt() {
        return LocalDate.now(clock).minusDays(properties.maxAgeDays());
    }
}
