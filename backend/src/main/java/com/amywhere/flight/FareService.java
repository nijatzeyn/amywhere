package com.amywhere.flight;

import com.amywhere.common.Maybe;
import com.amywhere.common.Missing;
import com.amywhere.common.TripDates;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/** Fares from the source, kept in the database and, for exact dates, briefly in memory. */
@Service
public class FareService {

    private static final Logger log = LoggerFactory.getLogger(FareService.class);

    private record ExactKey(Route route, TripDates trip) {
    }

    private record ExactFares(Optional<Fare> cheapest, Optional<Fare> cheapestDirect) {
    }

    private final TravelpayoutsClient source;
    private final FareStore store;
    private final FareProperties properties;
    private final Clock clock;
    private final Cache<ExactKey, ExactFares> confirmed;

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
        return confirm(route, trip).cheapest();
    }

    /** Like {@link #findConfirmed}, but falls back to the last known fare if the source is down. */
    public FareQuote quote(Route route, TripDates trip) {
        try {
            ExactFares fares = confirm(route, trip);
            return new FareQuote(
                    Maybe.of(fares.cheapest(), Missing.NO_FARE), fares.cheapestDirect().orElse(null));
        } catch (FareSourceException e) {
            log.warn("Quoting the last stored fare: {}", e.getMessage());
            Optional<Fare> stored = findStored(route, trip);
            return new FareQuote(
                    Maybe.of(stored, Missing.SOURCE_UNAVAILABLE), stored.filter(Fare::isDirect).orElse(null));
        }
    }

    private ExactFares confirm(Route route, TripDates trip) {
        return confirmed.get(new ExactKey(route, trip), key -> {
            List<Fare> fares = source.findByDates(route, trip.departOn(), trip.returnOn()).stream()
                    .filter(fare -> !fare.foundAt().isBefore(oldestFoundAt()))
                    .sorted(Comparator.comparingLong(Fare::priceAzn))
                    .toList();
            Optional<Fare> cheapest = fares.stream().findFirst();
            store.replaceExact(route, trip, cheapest, clock.instant());
            return new ExactFares(cheapest, fares.stream().filter(Fare::isDirect).findFirst());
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
