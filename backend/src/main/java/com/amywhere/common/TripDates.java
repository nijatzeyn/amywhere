package com.amywhere.common;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/** Departure and return day, both included in the trip. */
public record TripDates(LocalDate departOn, LocalDate returnOn) {

    public static TripDates of(LocalDate departOn, LocalDate returnOn, LocalDate today, AmywhereProperties limits) {
        if (departOn.isBefore(today)) {
            throw ApiException.badRequest("departOn", ErrorCode.DATE_IN_PAST, "Departure is in the past");
        }
        if (departOn.isAfter(today.plusMonths(limits.maxMonthsAhead()))) {
            throw ApiException.badRequest("departOn", ErrorCode.DATE_TOO_FAR, "Departure is too far ahead");
        }
        if (returnOn.isBefore(departOn)) {
            throw ApiException.badRequest(
                    "returnOn", ErrorCode.RETURN_BEFORE_DEPARTURE, "Return is before departure");
        }
        if (ChronoUnit.DAYS.between(departOn, returnOn) + 1 > limits.maxTripDays()) {
            throw ApiException.badRequest("returnOn", ErrorCode.TRIP_TOO_LONG, "Trip is too long");
        }
        return new TripDates(departOn, returnOn);
    }

    public int nights() {
        return (int) ChronoUnit.DAYS.between(departOn, returnOn);
    }

    /** Both the departure and the return day count. */
    public int days() {
        return nights() + 1;
    }
}
