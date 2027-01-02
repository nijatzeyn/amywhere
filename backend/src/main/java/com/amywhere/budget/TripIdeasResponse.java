package com.amywhere.budget;

import java.util.List;

/** {@code originSupported} is false if fares from this origin are not collected in advance. */
public record TripIdeasResponse(boolean originSupported, List<TripSummary> ideas) {
}
