package com.amywhere.flight;

import com.amywhere.common.AmywhereProperties;
import com.amywhere.common.ParallelTasks;
import com.amywhere.common.TripDates;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.function.Supplier;
import org.springframework.stereotype.Component;

/** Finds cheaper or available dates near the requested trip, with the same number of days. */
@Component
public class AlternativeDatesFinder {

    /** Rarely a stored fare is gone when we confirm it; then one more round tries the next ones. */
    private static final int MAX_ROUNDS = 2;

    private final FareService fares;
    private final FareProperties properties;
    private final AmywhereProperties limits;
    private final Clock clock;
    private final ParallelTasks tasks;

    AlternativeDatesFinder(
            FareService fares,
            FareProperties properties,
            AmywhereProperties limits,
            Clock clock,
            ParallelTasks tasks) {
        this.fares = fares;
        this.properties = properties;
        this.limits = limits;
        this.clock = clock;
        this.tasks = tasks;
    }

    /**
     * Cheapest first, but days that are too late for a visa come last and only fill free places.
     * Every returned fare was confirmed for its exact dates.
     */
    public List<Fare> find(Route route, TripDates trip, Predicate<LocalDate> tooLateForVisa) {
        Comparator<Fare> order = Comparator.<Fare, Boolean>comparing(fare -> tooLateForVisa.test(fare.departOn()))
                .thenComparingLong(Fare::priceAzn)
                .thenComparing(Fare::departOn);
        LocalDate today = LocalDate.now(clock);
        LocalDate earliest = trip.departOn().minusDays(properties.alternativeWindowDays());
        LocalDate from = earliest.isBefore(today) ? today : earliest;
        LocalDate latest = trip.departOn().plusDays(properties.alternativeWindowDays());
        LocalDate lastAllowed = limits.latestDeparture(today);
        LocalDate to = latest.isAfter(lastAllowed) ? lastAllowed : latest;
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
            tasks.runAll(checks).forEach(found::add);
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
        tasks.runAll(loads);
    }
}
