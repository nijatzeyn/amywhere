package com.amywhere.budget;

import com.amywhere.budget.AnywhereResult.Item;
import com.amywhere.budget.AnywhereResult.PopularitySource;
import com.amywhere.budget.AnywhereResult.Visa;
import com.amywhere.common.AmywhereProperties;
import com.amywhere.common.Maybe;
import com.amywhere.common.ParallelTasks;
import com.amywhere.common.TripDates;
import com.amywhere.destination.Destination;
import com.amywhere.destination.DestinationService;
import com.amywhere.exchangerate.AznConverter;
import com.amywhere.exchangerate.ExchangeRateService;
import com.amywhere.flight.FareQuote;
import com.amywhere.flight.FareResponse;
import com.amywhere.flight.FareService;
import com.amywhere.flight.PopularDirections;
import com.amywhere.flight.PopularDirections.Popular;
import com.amywhere.flight.Route;
import com.amywhere.visa.VisaService;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.function.Supplier;
import java.util.stream.IntStream;
import org.springframework.stereotype.Service;

/** Every destination for the same dates. The client sorts and filters the list. */
@Service
class AnywhereService {

    private final DestinationService destinations;
    private final FareService fares;
    private final PopularDirections popularDirections;
    private final TripCostCalculator calculator;
    private final VisaService visas;
    private final ExchangeRateService exchangeRates;
    private final ParallelTasks tasks;
    private final AmywhereProperties properties;
    private final Clock clock;

    AnywhereService(
            DestinationService destinations,
            FareService fares,
            PopularDirections popularDirections,
            TripCostCalculator calculator,
            VisaService visas,
            ExchangeRateService exchangeRates,
            ParallelTasks tasks,
            AmywhereProperties properties,
            Clock clock) {
        this.destinations = destinations;
        this.fares = fares;
        this.popularDirections = popularDirections;
        this.calculator = calculator;
        this.visas = visas;
        this.exchangeRates = exchangeRates;
        this.tasks = tasks;
        this.properties = properties;
        this.clock = clock;
    }

    AnywhereResult find(String originParameter, LocalDate departOn, LocalDate returnOn, String citizenship) {
        TripDates trip = TripDates.of(departOn, returnOn, LocalDate.now(clock), properties);
        String origin = Route.checkOrigin(originParameter);
        List<Destination> cities =
                destinations.findAll().stream().filter(city -> !city.hasCode(origin)).toList();
        cities.forEach(city -> visas.warningFor(citizenship, city.getCountryCode(), departOn));   // checks the format

        var popularSearch = tasks.start(() -> popularDirections.from(origin));
        List<FareQuote> quotes = tasks.getAll(cities.stream()
                .<Supplier<FareQuote>>map(city -> () -> fares.quote(new Route(origin, city.getIata()), trip))
                .toList());
        Popular popular = popularSearch.join()
                .filter(found -> cities.stream().anyMatch(city -> found.cities().contains(city.getIata())))
                .orElse(null);

        AznConverter converter = exchangeRates.currentConverter();
        return new AnywhereResult(
                IntStream.range(0, cities.size())
                        .mapToObj(i -> item(cities.get(i), quotes.get(i), trip, citizenship, popular, converter))
                        .toList(),
                popular == null ? null : new PopularitySource(
                        "Travelpayouts", "https://www.travelpayouts.com/", popular.checkedAt()));
    }

    private Item item(
            Destination city,
            FareQuote quote,
            TripDates trip,
            String citizenship,
            Popular popular,
            AznConverter converter) {
        TripCosts costs = calculator.calculate(city, trip, quote.cheapest(), citizenship, false, converter);
        return new Item(
                city.getId(),
                quote.cheapest().map(FareResponse::from),
                quote.direct() == null ? null : FareResponse.from(quote.direct()),
                quote.cheapest().isPresent() ? costs.total() : Maybe.missing(quote.cheapest().reason()),
                costs.includes(CostKind.VISA),
                costs.visaServiceFeeIncluded(),
                costs.insuranceCostIncluded(),
                costs.includes(CostKind.LOCAL_FEES),
                costs.visa().map(visa -> new Visa(visa.requirement(), visa.status(), visa.warningLevel())),
                popular == null ? null : popular.cities().contains(city.getIata()));
    }
}
