package com.amywhere.place;

import com.amywhere.event.EventResponse;
import com.amywhere.localfee.LocalFeeResponse;
import com.amywhere.risk.RiskResponse;
import java.util.List;

/** A null list means that nobody has collected this for the city yet; an empty one means there is none. */
public record ContentResponse(
        List<EventResponse> events,
        List<RiskResponse> risks,
        List<PlaceResponse> places,
        List<LocalFeeResponse> localFees) {
}
