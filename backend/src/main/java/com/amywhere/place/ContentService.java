package com.amywhere.place;

import com.amywhere.common.AmywhereProperties;
import com.amywhere.common.AppLocale;
import com.amywhere.common.TripDates;
import com.amywhere.destination.DestinationService;
import com.amywhere.exchangerate.AznConverter;
import com.amywhere.exchangerate.ExchangeRateService;
import com.amywhere.event.EventService;
import com.amywhere.localfee.LocalFeeService;
import com.amywhere.risk.RiskService;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ContentService {

    private final PlaceRepository places;
    private final EventService events;
    private final RiskService risks;
    private final LocalFeeService localFees;
    private final DestinationService destinations;
    private final ExchangeRateService exchangeRates;
    private final AmywhereProperties properties;
    private final Clock clock;

    ContentService(
            PlaceRepository places,
            EventService events,
            RiskService risks,
            LocalFeeService localFees,
            DestinationService destinations,
            ExchangeRateService exchangeRates,
            AmywhereProperties properties,
            Clock clock) {
        this.places = places;
        this.events = events;
        this.risks = risks;
        this.localFees = localFees;
        this.destinations = destinations;
        this.exchangeRates = exchangeRates;
        this.properties = properties;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public ContentResponse getContent(
            String destinationId, LocalDate departOn, LocalDate returnOn, AppLocale locale) {
        LocalDate today = LocalDate.now(clock);
        TripDates trip = TripDates.of(departOn, returnOn, today, properties);
        destinations.get(destinationId);   // 404 if unknown

        AznConverter converter = exchangeRates.currentConverter();
        LocalDate staleBefore = today.minusDays(properties.contentStaleAfterDays());
        List<PlaceResponse> responses = places.findByDestinationIdOrderByPosition(destinationId).stream()
                .map(place -> PlaceResponse.from(
                        place, locale, TripCost.of(place, trip), converter, staleBefore))
                .toList();
        return new ContentResponse(
                events.find(destinationId, trip, locale),
                risks.find(destinationId, trip, locale),
                responses,
                localFees.find(destinationId, trip, locale, converter));
    }
}
