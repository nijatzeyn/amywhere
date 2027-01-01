package com.amywhere.flight;

import com.amywhere.common.Maybe;
import java.util.List;

/** {@code deeplink} is always present: without a fare the person can still search on the ticket site. */
public record FlightPriceResponse(
        Maybe<FareResponse> fare, String deeplink, List<AlternativeFareResponse> alternativeDates) {
}
