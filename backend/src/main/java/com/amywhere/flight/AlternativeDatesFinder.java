package com.amywhere.flight;

import com.amywhere.common.TripDates;
import jakarta.annotation.PreDestroy;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Predicate;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/** Finds cheaper or available dates near the requested trip, with the same number of days. */
@Component
class AlternativeDatesFinder {

    private static final Logger log = LoggerFactory.getLogger(AlternativeDatesFinder.class);

    /** Rarely a stored fare is gone when we confirm it; then one more round tries the next ones. */
    private static final int MAX_ROUNDS = 2;

    private final FareService fares;
    private final FareProperties properties;
    private final Clock clock;
    private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();

    AlternativeDatesFinder(FareService fares, FareProperties properties, Clock clock) {
        this.fares = fares;
        this.properties = properties;
        this.clock = clock;
    }

    /**
     * Cheapest first, but days that are too late for a visa come last and only fill free places.
     * Every returned fare was confirmed for its exact dates.
     */
    List<Fare> find(Route route, TripDates trip, Predicate<LocalDate> tooLateForVisa) {
        Comparator<Fare> order = Comparator.<Fare, Boolean>comparing(fare -> tooLateForVisa.test(fare.departOn()))
                .thenComparingLong(Fare::priceAzn)
                .thenComparing(Fare::departOn);
        LocalDate today = LocalDate.now(clock);
        LocalDate earliest = trip.departOn().minusDays(properties.alternativeWindowDays());
        LocalDate from = earliest.isBefore(today) ? today : earliest;
        LocalDate to = trip.departOn().plusDays(properties.alternativeWindowDays());
        int nights = (int) ChronoUnit.DAYS.between(trip.departOn(), trip.returnOn());

        loadMissingMonths(route, from, to, nights);
        List<Fare> candidates = fares.findCandidates(route, from, to, nights).stream()
                .filter(fare -> !fare.departOn().equals(trip.departOn()))
                .sorted(order)
                .toList();

        List<Fare> found = new ArrayList<>();
        int next = 0;
        for (int round = 0; round < MAX_ROUNDS && next < candidates.size(); round++) {
            int end = Math.min(candidates.size(), next + properties.maxAlternatives() - found.size());
            List<Supplier<Optional<Fare>>> checks = candidates.subList(next, end).stream()
                    .<Supplier<Optional<Fare>>>map(fare -> () ->
                            fares.findConfirmed(route, new TripDates(fare.departOn(), fare.returnOn())))
                    .toList();
            runAll(checks).forEach(found::add);
            next = end;
        }
        found.sort(order);
        return found;
    }

    private void loadMissingMonths(Route route, LocalDate from, LocalDate to, int nights) {
        List<Supplier<Optional<Fare>>> loads = from.datesUntil(to.plusDays(1))
                .map(day -> new MonthPair(YearMonth.from(day), YearMonth.from(day.plusDays(nights))))
                .distinct()
                .filter(months -> !fares.isFresh(route, months))
                .<Supplier<Optional<Fare>>>map(months -> () -> {
                    fares.refreshMonth(route, months);
                    return Optional.empty();
                })
                .toList();
        runAll(loads);
    }

    /** Runs the tasks at the same time. A failed task only means fewer suggestions. */
    private List<Fare> runAll(List<Supplier<Optional<Fare>>> tasks) {
        List<CompletableFuture<Optional<Fare>>> running = tasks.stream()
                .map(task -> CompletableFuture.supplyAsync(task, executor).exceptionally(e -> {
                    log.warn("Could not load alternative dates: {}", e.toString());
                    return Optional.empty();
                }))
                .toList();
        return running.stream().map(CompletableFuture::join).flatMap(Optional::stream).toList();
    }

    @PreDestroy
    void close() {
        executor.close();
    }
}
