package com.amywhere.budget;

import com.amywhere.budget.SuggestionFinder.Suggestions;
import com.amywhere.budget.SurpriseResult.Kind;
import com.amywhere.budget.SurpriseResult.Reason;
import com.amywhere.budget.SurpriseResult.Result;
import com.amywhere.common.AmywhereProperties;
import com.amywhere.common.ApiException;
import com.amywhere.common.AppLocale;
import com.amywhere.common.ErrorCode;
import com.amywhere.common.Maybe;
import com.amywhere.common.Missing;
import com.amywhere.common.ParallelTasks;
import com.amywhere.common.TripDates;
import com.amywhere.destination.Destination;
import com.amywhere.event.EventResponse;
import com.amywhere.event.EventService;
import com.amywhere.exchangerate.AznConverter;
import com.amywhere.exchangerate.ExchangeRateService;
import com.amywhere.flight.Fare;
import com.amywhere.flight.FareService;
import com.amywhere.flight.Route;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import org.springframework.stereotype.Service;

/** Picks destinations for people who only know their budget and dates. */
@Service
class SurpriseService {

    private final SuggestionFinder finder;
    private final FareService fares;
    private final EventService events;
    private final ExchangeRateService exchangeRates;
    private final ParallelTasks tasks;
    private final AmywhereProperties properties;
    private final BudgetProperties budgetProperties;
    private final Clock clock;

    SurpriseService(
            SuggestionFinder finder,
            FareService fares,
            EventService events,
            ExchangeRateService exchangeRates,
            ParallelTasks tasks,
            AmywhereProperties properties,
            BudgetProperties budgetProperties,
            Clock clock) {
        this.finder = finder;
        this.fares = fares;
        this.events = events;
        this.exchangeRates = exchangeRates;
        this.tasks = tasks;
        this.properties = properties;
        this.budgetProperties = budgetProperties;
        this.clock = clock;
    }

    SurpriseResult find(SurpriseRequest request) {
        request.validate();
        checkCitizenship(request.citizenship());
        TripDates trip = tripOf(request);
        String origin = Route.checkOrigin(
                request.origin() == null ? BudgetService.DEFAULT_ORIGIN : request.origin());
        Budget budget = new Budget(
                request.budget().wholeManats(), BudgetMode.WHOLE_TRIP, budgetProperties.nearLimitPercent());
        AznConverter converter = exchangeRates.currentConverter();

        List<Destination> cities = finder.findPossibleCities(origin, trip, request.citizenship(), converter);
        List<Maybe<Fare>> prices = tasks.getAll(cities.stream()
                .<Supplier<Maybe<Fare>>>map(
                        city -> () -> fares.quote(new Route(origin, city.getIata()), trip).cheapest())
                .toList());
        List<Suggestion> found = new ArrayList<>();
        for (int i = 0; i < cities.size(); i++) {
            finder.evaluate(cities.get(i), prices.get(i), trip, request.citizenship(), budget, converter)
                    .ifPresent(found::add);
        }

        List<Suggestion> fitting = found.stream()
                .filter(suggestion -> suggestion.verdict() != Verdict.NOT_ENOUGH)
                .sorted(SuggestionFinder.BEST_FIRST)
                .limit(budgetProperties.maxSurpriseResults())
                .toList();
        Suggestions shown = fitting.isEmpty() ? finder.nearest(found, budget) : new Suggestions(null, fitting);
        return new SurpriseResult(
                shown.items().stream()
                        .map(suggestion -> new Result(suggestion, reasonFor(suggestion, trip, request.locale())))
                        .toList(),
                shown.type(),
                prices.stream().anyMatch(price -> price.reason() == Missing.SOURCE_UNAVAILABLE));
    }

    private void checkCitizenship(String citizenship) {
        if (citizenship == null) {
            throw ApiException.badRequest(
                    "citizenship", ErrorCode.CITIZENSHIP_REQUIRED, "Citizenship is required");
        }
        if (!properties.supportedCitizenships().contains(citizenship)) {
            throw ApiException.badRequest(
                    "citizenship", ErrorCode.CITIZENSHIP_UNSUPPORTED, "Citizenship is not supported yet");
        }
    }

    /** Checks the length first, because the person entered days and not a return date. */
    private TripDates tripOf(SurpriseRequest request) {
        int days = request.days();
        if (days < 1) {
            throw ApiException.badRequest("days", ErrorCode.INVALID_INPUT, "A trip has at least one day");
        }
        if (days > properties.maxTripDays()) {
            throw ApiException.badRequest("days", ErrorCode.TRIP_TOO_LONG, "Trip is too long");
        }
        return TripDates.of(
                request.departOn(), request.departOn().plusDays(days - 1), LocalDate.now(clock), properties);
    }

    /** A confirmed event during the trip says more than the price. */
    private Reason reasonFor(Suggestion suggestion, TripDates trip, AppLocale locale) {
        List<EventResponse> ofCity = events.find(suggestion.trip().destinationId(), trip, locale);
        return ofCity == null ? new Reason(Kind.PRICE, null) : ofCity.stream()
                .filter(event -> event.placement() == EventResponse.Placement.DURING_TRIP && event.dateConfirmed())
                .findFirst()
                .map(event -> new Reason(Kind.EVENT, event.name()))
                .orElse(new Reason(Kind.PRICE, null));
    }
}
