package com.amywhere.place;

import com.amywhere.common.AppLocale;
import com.amywhere.common.MoneyRange;
import com.amywhere.common.SourceStatus;
import com.amywhere.destination.ImageResponse;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;

/** {@code cost} is null when the price is unknown and 0-0 when entry is free. */
public record PlaceResponse(
        String id,
        PlaceKind kind,
        String name,
        String description,
        MoneyRange cost,
        String mapUrl,
        ImageResponse image,
        String note,
        boolean checkBeforeVisit,
        String sourceUrl,
        LocalDate checkedAt,
        SourceStatus status,
        @JsonProperty("isStale") boolean isStale,
        AppLocale contentLocale) {

    private static final String MAP_URL = "https://www.google.com/maps/search/?api=1&query=";

    static PlaceResponse from(Place place, AppLocale locale, TripCost tripCost, LocalDate staleBefore) {
        PlaceText text = place.getTexts().get(locale.code());
        Source source = tripCost.source();
        return new PlaceResponse(
                place.getId(),
                place.getKind(),
                text.name(),
                text.description(),
                tripCost.cost(),
                MAP_URL + URLEncoder.encode(place.getMapQuery(), StandardCharsets.UTF_8),
                null,
                text.note(),
                place.isCheckBeforeVisit(),
                source.sourceUrl(),
                source.checkedAt(),
                source.status(),
                source.checkedAt().isBefore(staleBefore),
                locale);
    }
}
