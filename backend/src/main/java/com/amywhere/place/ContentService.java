package com.amywhere.place;

import com.amywhere.common.AmywhereProperties;
import com.amywhere.common.ApiException;
import com.amywhere.common.AppLocale;
import com.amywhere.common.ErrorCode;
import com.amywhere.common.TripDates;
import com.amywhere.destination.DestinationService;
import com.amywhere.exchangerate.AznConverter;
import com.amywhere.exchangerate.ExchangeRateService;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ContentService {

    private final PlaceRepository places;
    private final DestinationService destinations;
    private final ExchangeRateService exchangeRates;
    private final AmywhereProperties properties;
    private final Clock clock;

    ContentService(
            PlaceRepository places,
            DestinationService destinations,
            ExchangeRateService exchangeRates,
            AmywhereProperties properties,
            Clock clock) {
        this.places = places;
        this.destinations = destinations;
        this.exchangeRates = exchangeRates;
        this.properties = properties;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public ContentResponse getContent(
            String destinationId, LocalDate departOn, LocalDate returnOn, AppLocale locale) {
        LocalDate today = LocalDate.now(clock);
        TripDates trip = TripDates.of(departOn, returnOn, today, properties.maxTripDays());
        if (!destinations.exists(destinationId)) {
            throw ApiException.notFound(ErrorCode.DESTINATION_NOT_FOUND, "Unknown destination");
        }

        AznConverter converter = exchangeRates.currentConverter();
        LocalDate staleBefore = today.minusDays(properties.contentStaleAfterDays());
        List<PlaceResponse> responses = places.findByDestinationIdOrderByPosition(destinationId).stream()
                .map(place -> PlaceResponse.from(
                        place, locale, TripCost.of(place, trip), converter, staleBefore))
                .toList();
        return new ContentResponse(responses);
    }
}
