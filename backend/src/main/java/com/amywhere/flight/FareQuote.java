package com.amywhere.flight;

import com.amywhere.common.Maybe;

/**
 * Cheapest fare for exact dates. {@code direct} is the cheapest one without transfers in both
 * directions, or null.
 */
public record FareQuote(Maybe<Fare> cheapest, Fare direct) {
}
