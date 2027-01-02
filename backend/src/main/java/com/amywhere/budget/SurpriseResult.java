package com.amywhere.budget;

import com.fasterxml.jackson.annotation.JsonUnwrapped;
import com.fasterxml.jackson.annotation.JsonValue;
import java.util.List;

/**
 * {@code suggestionsType} is null if the results fit the budget; otherwise nothing fits and the results
 * are only near it. {@code pricesMissing} is true if the source did not answer for some cities, so an
 * empty answer does not prove that nothing fits.
 */
record SurpriseResult(List<Result> results, SuggestionFinder.Type suggestionsType, boolean pricesMissing) {

    record Result(@JsonUnwrapped Suggestion suggestion, Reason reason) {
    }

    /** {@code text} is the name of the event; null for a price, which the client words itself. */
    record Reason(Kind kind, String text) {
    }

    enum Kind {
        EVENT("event"),
        PRICE("price");

        private final String code;

        Kind(String code) {
            this.code = code;
        }

        @JsonValue
        public String code() {
            return code;
        }
    }
}
