package com.amywhere.budget;

import com.amywhere.common.Maybe;
import com.amywhere.common.Missing;
import com.amywhere.common.ParallelTasks;
import com.amywhere.common.SourceStatus;
import com.amywhere.common.TripDates;
import com.amywhere.common.WarningLevel;
import com.amywhere.destination.Destination;
import com.amywhere.destination.DestinationService;
import com.amywhere.exchangerate.AznConverter;
import com.amywhere.flight.Fare;
import com.amywhere.flight.Route;
import com.amywhere.visa.VisaService;
import com.amywhere.visa.VisaSummary;
import com.fasterxml.jackson.annotation.JsonValue;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.function.BiFunction;
import java.util.function.Supplier;
import org.springframework.stereotype.Component;

/** Finds other destinations for the same days that fit the budget better. */
@Component
class SuggestionFinder {

    enum Type {
        WITHIN_REACH("withinReach"),
        CHEAPEST_OVER_BUDGET("cheapestOverBudget");

        private final String code;

        Type(String code) {
            this.code = code;
        }

        @JsonValue
        public String code() {
            return code;
        }
    }

    /** {@code type} is null if there is nothing to suggest. */
    record Suggestions(Type type, List<Suggestion> items) {

        static Suggestions none() {
            return new Suggestions(null, List.of());
        }
    }

    private final DestinationService destinations;
    private final TripCostCalculator calculator;
    private final VisaService visas;
    private final ParallelTasks tasks;
    private final BudgetProperties properties;

    SuggestionFinder(
            DestinationService destinations,
            TripCostCalculator calculator,
            VisaService visas,
            ParallelTasks tasks,
            BudgetProperties properties) {
        this.destinations = destinations;
        this.calculator = calculator;
        this.visas = visas;
        this.tasks = tasks;
        this.properties = properties;
    }

    Suggestions find(
            Destination current,
            String origin,
            TripDates trip,
            String citizenship,
            Budget budget,
            BiFunction<Route, TripDates, Optional<Fare>> fares,
            AznConverter converter) {
        List<Supplier<Optional<Suggestion>>> checks = destinations.findAll().stream()
                .filter(city -> !city.getId().equals(current.getId()) && !city.hasCode(origin))
                .filter(city -> isVisaPossible(city, trip, citizenship, converter))
                .<Supplier<Optional<Suggestion>>>map(city -> () -> {
                    Optional<Fare> fare = fares.apply(new Route(origin, city.getIata()), trip);
                    TripCosts costs = calculator.calculate(
                            city, trip, Maybe.of(fare, Missing.NO_FARE), citizenship, false, converter);
                    return Optional.ofNullable(budget.priceOf(costs).value())
                            .map(price -> Suggestion.from(costs, price, budget));
                })
                .toList();
        List<Suggestion> found = tasks.runAll(checks);

        List<Suggestion> near = found.stream()
                .filter(suggestion -> budget.isNear(suggestion.trip().total()))
                .sorted(Comparator.comparing(Suggestion::verdict)
                        .thenComparing(suggestion -> suggestion.trip().visa().warningLevel())
                        .thenComparing(suggestion -> suggestion.trip().total().max()))
                .limit(properties.maxSuggestions())
                .toList();
        if (!near.isEmpty()) {
            return new Suggestions(Type.WITHIN_REACH, near);
        }
        List<Suggestion> cheapest = found.stream()
                .sorted(Comparator.comparing(suggestion -> suggestion.trip().total().max()))
                .limit(properties.maxSuggestions())
                .toList();
        return cheapest.isEmpty() ? Suggestions.none() : new Suggestions(Type.CHEAPEST_OVER_BUDGET, cheapest);
    }

    /** Only confirmed country rules are safe to recommend, and only if there is time for the visa. */
    private boolean isVisaPossible(Destination city, TripDates trip, String citizenship, AznConverter converter) {
        VisaSummary visa =
                visas.summarize(citizenship, city.getCountryCode(), trip.departOn(), converter).value();
        return visa != null
                && visa.status() == SourceStatus.CONFIRMED
                && visa.warningLevel() != WarningLevel.RED;
    }
}
