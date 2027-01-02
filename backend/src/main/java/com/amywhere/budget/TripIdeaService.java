package com.amywhere.budget;

import com.amywhere.common.Maybe;
import com.amywhere.common.ParallelTasks;
import com.amywhere.common.SourceStatus;
import com.amywhere.common.TripDates;
import com.amywhere.common.WarningLevel;
import com.amywhere.destination.Destination;
import com.amywhere.destination.DestinationService;
import com.amywhere.exchangerate.AznConverter;
import com.amywhere.exchangerate.ExchangeRateService;
import com.amywhere.flight.Fare;
import com.amywhere.flight.FareService;
import com.amywhere.flight.FareSourceException;
import com.amywhere.flight.Route;
import com.amywhere.visa.VisaService;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;
import java.util.stream.IntStream;
import org.springframework.stereotype.Service;

/** The cheapest short trip of each city in the coming weeks, from fares collected in advance. */
@Service
class TripIdeaService {

    /** Rarely a stored fare is gone when we confirm it; then the next cheapest one is tried. */
    private static final int MAX_TRIES = 3;

    private static final Comparator<TripSummary> CHEAPEST_FIRST =
            Comparator.<TripSummary>comparingLong(trip -> trip.total().max())
                    .thenComparingLong(trip -> trip.total().min())
                    .thenComparing(TripSummary::departOn);

    private final DestinationService destinations;
    private final FareService fares;
    private final TripCostCalculator calculator;
    private final VisaService visas;
    private final ExchangeRateService exchangeRates;
    private final ParallelTasks tasks;
    private final TripIdeaProperties properties;
    private final Clock clock;

    TripIdeaService(
            DestinationService destinations,
            FareService fares,
            TripCostCalculator calculator,
            VisaService visas,
            ExchangeRateService exchangeRates,
            ParallelTasks tasks,
            TripIdeaProperties properties,
            Clock clock) {
        this.destinations = destinations;
        this.fares = fares;
        this.calculator = calculator;
        this.visas = visas;
        this.exchangeRates = exchangeRates;
        this.tasks = tasks;
        this.properties = properties;
        this.clock = clock;
    }

    TripIdeasResponse find(String originParameter, String citizenship) {
        String origin = Route.checkOrigin(originParameter);
        if (!fares.mainOrigins().contains(origin)) {
            return new TripIdeasResponse(false, List.of());
        }
        AznConverter converter = exchangeRates.currentConverter();
        List<Supplier<Optional<TripSummary>>> searches = destinations.findAll().stream()
                .filter(city -> !city.hasCode(origin))
                .<Supplier<Optional<TripSummary>>>map(city -> () -> cheapestTrip(city, origin, citizenship, converter))
                .toList();
        List<TripSummary> ideas = tasks.runAll(searches).stream()
                .sorted(CHEAPEST_FIRST)
                .limit(properties.maxIdeas())
                .toList();
        return new TripIdeasResponse(true, ideas);
    }

    private Optional<TripSummary> cheapestTrip(
            Destination city, String origin, String citizenship, AznConverter converter) {
        Route route = new Route(origin, city.getIata());
        for (int i = 0; i < MAX_TRIES; i++) {
            Optional<TripSummary> stored = cheapestStoredTrip(city, route, citizenship, converter);
            if (stored.isEmpty()) {
                return Optional.empty();
            }
            TripDates dates = new TripDates(stored.get().departOn(), stored.get().returnOn());
            try {
                Optional<Fare> confirmed = fares.findConfirmed(route, dates);
                if (confirmed.isPresent()) {
                    return summarize(city, confirmed.get(), citizenship, converter);
                }
            } catch (FareSourceException e) {
                return stored;
            }
            // The fare is gone and no longer stored, so the next round finds another one.
        }
        return Optional.empty();
    }

    /** For one trip length only the fare differs much, so the cheapest fare of each length is enough. */
    private Optional<TripSummary> cheapestStoredTrip(
            Destination city, Route route, String citizenship, AznConverter converter) {
        LocalDate today = LocalDate.now(clock);
        return IntStream.rangeClosed(properties.minDays() - 1, properties.maxDays() - 1)
                .mapToObj(nights -> fares.findCandidates(route, today, today.plusDays(properties.daysAhead()), nights)
                        .stream()
                        .filter(fare -> !isTooLate(citizenship, city, fare.departOn()))
                        .findFirst())
                .flatMap(Optional::stream)
                .flatMap(fare -> summarize(city, fare, citizenship, converter).stream())
                .min(CHEAPEST_FIRST);
    }

    private boolean isTooLate(String citizenship, Destination city, LocalDate departOn) {
        return visas.warningFor(citizenship, city.getCountryCode(), departOn).orElse(null) == WarningLevel.RED;
    }

    /** Empty if the total is unknown, or if the visa rule of the country is not confirmed. */
    private Optional<TripSummary> summarize(
            Destination city, Fare fare, String citizenship, AznConverter converter) {
        TripCosts costs = calculator.calculate(
                city, new TripDates(fare.departOn(), fare.returnOn()), Maybe.of(fare), citizenship, false, converter);
        if (costs.visa().isPresent() && costs.visa().value().status() != SourceStatus.CONFIRMED) {
            return Optional.empty();
        }
        return Optional.ofNullable(costs.total().value()).map(total -> TripSummary.wholeTrip(costs, total));
    }
}
