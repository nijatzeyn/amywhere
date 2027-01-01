package com.amywhere.place;

import com.amywhere.common.MoneyRange;
import com.amywhere.common.TripDates;
import com.amywhere.exchangerate.AznConverter;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/** What a place costs during one trip, and the source that backs it. {@code cost} is null if unknown. */
record TripCost(MoneyRange cost, Source source) {

    static TripCost of(Place place, TripDates trip, AznConverter converter) {
        List<PlacePrice> prices = place.getPrices().stream()
                .filter(price -> price.overlaps(trip.departOn(), trip.returnOn()))
                .sorted(Comparator.comparing(PlacePrice::firstDay))
                .toList();
        // With several prices, show the source we trust least, so that doubt is never hidden.
        Source source = prices.stream()
                .map(PlacePrice::source)
                .max(Comparator.comparing(Source::status))
                .orElse(place.getSource());
        return new TripCost(range(prices, trip, converter).orElse(null), source);
    }

    /** Empty if the price is unknown, or cannot be converted, for even one day of the trip. */
    private static Optional<MoneyRange> range(List<PlacePrice> prices, TripDates trip, AznConverter converter) {
        LocalDate firstUncoveredDay = trip.departOn();
        MoneyRange total = null;
        for (PlacePrice price : prices) {
            if (!price.isKnown() || price.firstDay().isAfter(firstUncoveredDay)) {
                return Optional.empty();
            }
            Optional<MoneyRange> converted =
                    converter.convert(price.minAmount(), price.maxAmount(), price.currency());
            if (converted.isEmpty()) {
                return Optional.empty();
            }
            total = total == null ? converted.get() : union(total, converted.get());
            if (!price.lastDay().isBefore(trip.returnOn())) {
                return Optional.of(total);
            }
            firstUncoveredDay = price.lastDay().plusDays(1);
        }
        return Optional.empty();
    }

    private static MoneyRange union(MoneyRange a, MoneyRange b) {
        return MoneyRange.azn(Math.min(a.min(), b.min()), Math.max(a.max(), b.max()));
    }
}
