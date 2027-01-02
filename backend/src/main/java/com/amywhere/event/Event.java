package com.amywhere.event;

import com.amywhere.common.AppLocale;
import com.amywhere.common.TripDates;
import com.amywhere.content.Source;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Map;

record Event(
        String id,
        String destinationId,
        LocalDate startsOn,
        LocalDate endsOn,
        Source source,
        Map<AppLocale, Text> texts) {

    record Text(String name, String description, String note) {
    }

    /** Days between the closest days of trip and event: negative if the event is earlier, 0 if they overlap. */
    int shiftDays(TripDates trip) {
        if (endsOn.isBefore(trip.departOn())) {
            return (int) -ChronoUnit.DAYS.between(endsOn, trip.departOn());
        }
        return (int) Math.max(0, ChronoUnit.DAYS.between(trip.returnOn(), startsOn));
    }
}
