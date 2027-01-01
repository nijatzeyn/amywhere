package com.amywhere.flight;

import com.amywhere.common.AmywhereProperties;
import com.amywhere.common.ApiException;
import com.amywhere.common.ErrorCode;
import com.amywhere.common.Maybe;
import com.amywhere.common.Missing;
import com.amywhere.common.TripDates;
import com.amywhere.common.WarningLevel;
import com.amywhere.destination.Destination;
import com.amywhere.destination.DestinationService;
import com.amywhere.visa.VisaService;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Function;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
class FlightPriceService {

    private static final Logger log = LoggerFactory.getLogger(FlightPriceService.class);

    private final DestinationService destinations;
    private final VisaService visas;
    private final FareService fares;
    private final AlternativeDatesFinder alternatives;
    private final TicketLinks links;
    private final AmywhereProperties properties;
    private final Clock clock;

    FlightPriceService(
            DestinationService destinations,
            VisaService visas,
            FareService fares,
            AlternativeDatesFinder alternatives,
            TicketLinks links,
            AmywhereProperties properties,
            Clock clock) {
        this.destinations = destinations;
        this.visas = visas;
        this.fares = fares;
        this.alternatives = alternatives;
        this.links = links;
        this.properties = properties;
        this.clock = clock;
    }

    FlightPriceResponse getPrice(
            String destinationId, String origin, LocalDate departOn, LocalDate returnOn, String citizenship) {
        TripDates trip = TripDates.of(departOn, returnOn, LocalDate.now(clock), properties.maxTripDays());
        Destination destination = destinations.get(destinationId);
        Route route = route(origin, destination.getIata());
        Function<LocalDate, WarningLevel> visaWarning =
                day -> visas.warningFor(citizenship, destination.getCountryCode(), day).orElse(null);
        visaWarning.apply(departOn);   // rejects a malformed citizenship before any search
        String deeplink = links.search(route, trip);
        try {
            Optional<Fare> fare = fares.findConfirmed(route, trip);
            List<AlternativeFareResponse> otherDates =
                    alternatives.find(route, trip, day -> visaWarning.apply(day) == WarningLevel.RED).stream()
                            .map(other -> AlternativeFareResponse.from(other, visaWarning.apply(other.departOn())))
                            .toList();
            return new FlightPriceResponse(toResponse(fare, Missing.NO_FARE), deeplink, otherDates);
        } catch (FareSourceException e) {
            log.warn("Serving the last stored fare: {}", e.getMessage(), e);
            return new FlightPriceResponse(
                    toResponse(fares.findStored(route, trip), Missing.SOURCE_UNAVAILABLE), deeplink, List.of());
        }
    }

    private static Route route(String origin, String destination) {
        String code = origin.toUpperCase(Locale.ROOT);
        if (!code.matches("[A-Z]{3}")) {
            throw ApiException.badRequest("origin", ErrorCode.INVALID_INPUT, "Origin must be an IATA city code");
        }
        if (code.equals(destination)) {
            throw ApiException.badRequest(
                    "origin", ErrorCode.SAME_ORIGIN_AND_DESTINATION, "Origin and destination are the same city");
        }
        return new Route(code, destination);
    }

    private static Maybe<FareResponse> toResponse(Optional<Fare> fare, Missing reasonIfAbsent) {
        return fare.map(FareResponse::from).map(Maybe::of).orElseGet(() -> Maybe.missing(reasonIfAbsent));
    }
}
