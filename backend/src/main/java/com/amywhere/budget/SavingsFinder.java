package com.amywhere.budget;

import com.amywhere.budget.Saving.Change;
import com.amywhere.common.Maybe;
import com.amywhere.common.Money;
import com.amywhere.common.MoneyRange;
import com.amywhere.common.ParallelTasks;
import com.amywhere.common.TripDates;
import com.amywhere.common.WarningLevel;
import com.amywhere.exchangerate.AznConverter;
import com.amywhere.flight.AlternativeDatesFinder;
import com.amywhere.flight.Fare;
import com.amywhere.flight.FareService;
import com.amywhere.flight.Route;
import com.amywhere.visa.VisaService;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.springframework.stereotype.Component;

/** Makes the requested trip cheaper with other dates, fewer nights or a cheaper stay. */
@Component
class SavingsFinder {

    private final TripCostCalculator calculator;
    private final FareService fares;
    private final AlternativeDatesFinder otherDates;
    private final VisaService visas;
    private final ParallelTasks tasks;
    private final BudgetProperties properties;

    SavingsFinder(
            TripCostCalculator calculator,
            FareService fares,
            AlternativeDatesFinder otherDates,
            VisaService visas,
            ParallelTasks tasks,
            BudgetProperties properties) {
        this.calculator = calculator;
        this.fares = fares;
        this.otherDates = otherDates;
        this.visas = visas;
        this.tasks = tasks;
        this.properties = properties;
    }

    /** One version of the trip. {@code price} is what the budget is compared with. */
    private record Option(List<Change> changes, TripDates trip, Fare fare, MoneyRange price) {
    }

    /** The trip that is being made cheaper, with everything needed to price another version of it. */
    private record Request(
            TripCosts costs, Route route, String citizenship, Budget budget, MoneyRange price, AznConverter converter) {
    }

    List<Saving> find(
            TripCosts costs, MoneyRange price, Route route, String citizenship, Budget budget, AznConverter converter) {
        Request request = new Request(costs, route, citizenship, budget, price, converter);
        boolean wholeTrip = budget.mode() == BudgetMode.WHOLE_TRIP;

        var dates = tasks.start(() -> cheapestOtherDates(request, costs.trip(), List.of()));
        List<Option> shorterTrips = wholeTrip ? shorterTrips(request) : List.of();
        Optional<Option> nights = fewerNights(request, shorterTrips);
        Optional<Option> stay = wholeTrip ? cheaperStay(request, costs.trip(), costs.fare().value(), List.of())
                : Optional.empty();
        List<Option> options = new ArrayList<>(
                Stream.of(dates.join(), nights, stay).flatMap(Optional::stream).toList());

        if (wholeTrip && options.stream().noneMatch(option -> fits(request, option))) {
            boolean oneChangeHelps = options.stream().anyMatch(option -> isEnoughChange(request, option));
            Stream.of(
                            nights.flatMap(o -> cheapestOtherDates(request, o.trip(), o.changes())),
                            fewerNightsAndCheaperStay(request, shorterTrips, nights),
                            dates.join().flatMap(o -> withCheaperStay(request, o)))
                    .flatMap(Optional::stream)
                    .filter(pair -> !oneChangeHelps || fits(request, pair))
                    .forEach(options::add);
        }
        return options.stream()
                .filter(option -> option.price().max() < price.max() && budget.isNear(option.price()))
                .sorted(Comparator.<Option, Boolean>comparing(option -> !isEnoughChange(request, option))
                        .thenComparing(option -> option.changes().size())
                        .thenComparing(option -> option.price().max()))
                .map(option -> new Saving(
                        option.changes(), option.price(), Money.azn(price.max() - option.price().max())))
                .toList();
    }

    private static boolean fits(Request request, Option option) {
        return request.budget().verdictFor(option.price()) == Verdict.ENOUGH;
    }

    private static boolean isEnoughChange(Request request, Option option) {
        Budget budget = request.budget();
        return budget.verdictFor(option.price()).isBetterThan(budget.verdictFor(request.price()));
    }

    /** Never suggests dates that are too late for a visa. */
    private Optional<Option> cheapestOtherDates(Request request, TripDates trip, List<Change> before) {
        String countryCode = request.costs().destination().getCountryCode();
        return otherDates.find(request.route(), trip, day -> isTooLate(request, countryCode, day)).stream()
                .filter(fare -> !isTooLate(request, countryCode, fare.departOn()))
                .findFirst()
                .flatMap(fare -> option(
                        request, new TripDates(fare.departOn(), fare.returnOn()), fare, false,
                        append(before, Change.otherDates(fare.departOn(), fare.returnOn()))));
    }

    private boolean isTooLate(Request request, String countryCode, LocalDate departOn) {
        return visas.warningFor(request.citizenship(), countryCode, departOn).orElse(null) == WarningLevel.RED;
    }

    /** The same trip with one night less, two nights less and so on, if there is a ticket. */
    private List<Option> shorterTrips(Request request) {
        TripDates trip = request.costs().trip();
        int maxCut = Math.min(properties.maxFewerNights(), trip.nights() - 1);
        List<Supplier<Optional<Option>>> checks = IntStream.rangeClosed(1, maxCut)
                .mapToObj(cut -> new TripDates(trip.departOn(), trip.returnOn().minusDays(cut)))
                .<Supplier<Optional<Option>>>map(shorter -> () -> fares.findConfirmed(request.route(), shorter)
                        .flatMap(fare -> option(request, shorter, fare, false,
                                List.of(Change.fewerNights(shorter.nights())))))
                .toList();
        return tasks.runAll(checks);
    }

    /** The smallest cut that is enough, or else the cheapest one. */
    private static Optional<Option> fewerNights(Request request, List<Option> shorterTrips) {
        return shorterTrips.stream()
                .filter(option -> isEnoughChange(request, option))
                .findFirst()
                .or(() -> shorterTrips.stream().min(Comparator.comparing(option -> option.price().max())));
    }

    /** The smallest cut that fits the budget together with a cheaper stay, or else {@code nights} with it. */
    private Optional<Option> fewerNightsAndCheaperStay(
            Request request, List<Option> shorterTrips, Optional<Option> nights) {
        return shorterTrips.stream()
                .flatMap(option -> withCheaperStay(request, option).stream())
                .filter(option -> fits(request, option))
                .findFirst()
                .or(() -> nights.flatMap(option -> withCheaperStay(request, option)));
    }

    private Optional<Option> withCheaperStay(Request request, Option option) {
        return cheaperStay(request, option.trip(), option.fare(), option.changes());
    }

    private Optional<Option> cheaperStay(Request request, TripDates trip, Fare fare, List<Change> before) {
        TripCosts costs = calculate(request, trip, fare, true);
        return costs.components().stream()
                .filter(component -> component.kind() == CostKind.LODGING && component.range().isPresent())
                .findFirst()
                .flatMap(lodging -> option(request, trip, fare, true,
                        append(before, Change.cheaperStay(lodging.range().value()))));
    }

    private Optional<Option> option(
            Request request, TripDates trip, Fare fare, boolean cheapStay, List<Change> changes) {
        Maybe<MoneyRange> price = request.budget().priceOf(calculate(request, trip, fare, cheapStay));
        return Optional.ofNullable(price.value()).map(value -> new Option(changes, trip, fare, value));
    }

    private TripCosts calculate(Request request, TripDates trip, Fare fare, boolean cheapStay) {
        return calculator.calculate(
                request.costs().destination(), trip, Maybe.of(fare), request.citizenship(), cheapStay,
                request.converter());
    }

    private static List<Change> append(List<Change> changes, Change change) {
        return Stream.concat(changes.stream(), Stream.of(change)).toList();
    }
}
