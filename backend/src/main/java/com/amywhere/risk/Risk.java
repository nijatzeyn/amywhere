package com.amywhere.risk;

import com.amywhere.common.AppLocale;
import com.amywhere.common.TripDates;
import com.amywhere.content.Source;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Either {@code months} (every year) or the dates (one period) say when it applies. {@code endsOn} is
 * null if the end is not announced.
 */
record Risk(
        String id,
        String destinationId,
        RiskKind kind,
        Set<Integer> months,
        LocalDate startsOn,
        LocalDate endsOn,
        Source source,
        Map<AppLocale, Text> texts) {

    record Text(String impact, String advice) {
    }

    /** Months of the trip with this risk, in the order of the trip; empty if it does not apply. */
    List<Integer> monthsDuring(TripDates trip) {
        return trip.dates()
                .filter(this::appliesOn)
                .map(LocalDate::getMonthValue)
                .distinct()
                .toList();
    }

    private boolean appliesOn(LocalDate day) {
        return startsOn == null
                ? months.contains(day.getMonthValue())
                : !day.isBefore(startsOn) && (endsOn == null || !day.isAfter(endsOn));
    }
}
