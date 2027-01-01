package com.amywhere.place;

import com.amywhere.common.TripDates;
import com.amywhere.content.Source;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/** What a place costs during one trip, and the source that backs it. {@code cost} is null if unknown. */
record TripCost(LocalCost cost, Source source) {

    static TripCost of(Place place, TripDates trip) {
        List<PlacePrice> prices = place.getPrices().stream()
                .filter(price -> price.overlaps(trip.departOn(), trip.returnOn()))
                .sorted(Comparator.comparing(PlacePrice::firstDay))
                .toList();
        // With several prices, show the source we trust least, so that doubt is never hidden.
        Source source = prices.stream()
                .map(PlacePrice::source)
                .max(Comparator.comparing(Source::status))
                .orElse(place.getSource());
        return new TripCost(range(prices, trip).orElse(null), source);
    }

    /** Empty if the price is unknown for even one day of the trip. */
    private static Optional<LocalCost> range(List<PlacePrice> prices, TripDates trip) {
        if (!coverWholeTrip(prices, trip) || !prices.stream().allMatch(PlacePrice::isKnown)) {
            return Optional.empty();
        }
        BigDecimal min = prices.stream().map(PlacePrice::minAmount).min(Comparator.naturalOrder()).orElseThrow();
        BigDecimal max = prices.stream().map(PlacePrice::maxAmount).max(Comparator.naturalOrder()).orElseThrow();
        // The file reader guarantees one currency per place.
        return Optional.of(new LocalCost(min, max, prices.getFirst().currency()));
    }

    private static boolean coverWholeTrip(List<PlacePrice> sortedPrices, TripDates trip) {
        LocalDate firstUncoveredDay = trip.departOn();
        for (PlacePrice price : sortedPrices) {
            if (price.firstDay().isAfter(firstUncoveredDay)) {
                return false;
            }
            if (!price.lastDay().isBefore(trip.returnOn())) {
                return true;
            }
            firstUncoveredDay = price.lastDay().plusDays(1);
        }
        return false;
    }
}
