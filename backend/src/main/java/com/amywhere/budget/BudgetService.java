package com.amywhere.budget;

import com.amywhere.budget.SuggestionFinder.Suggestions;
import com.amywhere.common.AmywhereProperties;
import com.amywhere.common.Maybe;
import com.amywhere.common.Missing;
import com.amywhere.common.Money;
import com.amywhere.common.MoneyRange;
import com.amywhere.common.ParallelTasks;
import com.amywhere.common.TripDates;
import com.amywhere.destination.Destination;
import com.amywhere.destination.DestinationService;
import com.amywhere.exchangerate.AznConverter;
import com.amywhere.exchangerate.ExchangeRateService;
import com.amywhere.flight.Fare;
import com.amywhere.flight.FareService;
import com.amywhere.flight.FareSourceException;
import com.amywhere.flight.Route;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/** Compares a budget with the price of a trip. The budget is neither stored nor logged. */
@Service
class BudgetService {

    private static final Logger log = LoggerFactory.getLogger(BudgetService.class);
    private static final String DEFAULT_ORIGIN = "BAK";

    private final DestinationService destinations;
    private final FareService fares;
    private final TripCostCalculator calculator;
    private final SavingsFinder savingsFinder;
    private final SuggestionFinder suggestionFinder;
    private final ExchangeRateService exchangeRates;
    private final ParallelTasks tasks;
    private final AmywhereProperties properties;
    private final BudgetProperties budgetProperties;
    private final Clock clock;

    BudgetService(
            DestinationService destinations,
            FareService fares,
            TripCostCalculator calculator,
            SavingsFinder savingsFinder,
            SuggestionFinder suggestionFinder,
            ExchangeRateService exchangeRates,
            ParallelTasks tasks,
            AmywhereProperties properties,
            BudgetProperties budgetProperties,
            Clock clock) {
        this.destinations = destinations;
        this.fares = fares;
        this.calculator = calculator;
        this.savingsFinder = savingsFinder;
        this.suggestionFinder = suggestionFinder;
        this.exchangeRates = exchangeRates;
        this.tasks = tasks;
        this.properties = properties;
        this.budgetProperties = budgetProperties;
        this.clock = clock;
    }

    BudgetEstimate estimate(BudgetRequest request) {
        request.validate();
        TripDates trip = TripDates.of(
                request.departOn(), request.returnOn(), LocalDate.now(clock), properties.maxTripDays());
        Destination destination = destinations.get(request.destinationId());
        Route route = Route.of(
                request.origin() == null ? DEFAULT_ORIGIN : request.origin(), destination.getIata());
        AznConverter converter = exchangeRates.currentConverter();

        Maybe<Fare> fare;
        boolean sourceIsUp = true;
        try {
            fare = Maybe.of(fares.findConfirmed(route, trip), Missing.NO_FARE);
        } catch (FareSourceException e) {
            log.warn("Estimating with the last stored fare: {}", e.getMessage());
            fare = Maybe.of(fares.findStored(route, trip), Missing.SOURCE_UNAVAILABLE);
            sourceIsUp = false;
        }
        TripCosts costs = calculator.calculate(destination, trip, fare, request.citizenship(), false, converter);
        if (request.budget() == null || !costs.visa().isPresent()) {
            return BudgetEstimate.withoutVerdict(costs);
        }
        Budget budget =
                new Budget(request.budget().amount(), request.mode(), budgetProperties.nearLimitPercent());
        MoneyRange price = budget.priceOf(costs).value();
        if (price == null) {
            return BudgetEstimate.withoutVerdict(costs);
        }

        Verdict verdict = budget.verdictFor(price);
        List<Saving> savings = List.of();
        Suggestions suggestions = Suggestions.none();
        if (verdict != Verdict.ENOUGH) {
            boolean askSource = sourceIsUp;
            var search = tasks.start(() -> suggestionFinder.find(
                    destination, route.origin(), trip, request.citizenship(), budget,
                    askSource ? fares::findConfirmed : fares::findStored, converter));
            if (askSource) {
                savings = savingsFinder.find(costs, price, route, request.citizenship(), budget, converter);
            }
            suggestions = search.join();
        }
        long ticketGap = fare.value().priceAzn() - budget.amount();
        return BudgetEstimate.of(
                costs,
                verdict,
                ticketGap > 0 ? Money.azn(ticketGap) : null,
                budget.mode() == BudgetMode.WHOLE_TRIP ? budget.shortfallFor(price) : null,
                savings,
                suggestions);
    }
}
