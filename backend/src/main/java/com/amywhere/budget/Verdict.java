package com.amywhere.budget;

import com.amywhere.common.MoneyRange;
import com.fasterxml.jackson.annotation.JsonValue;
import java.util.Locale;

/** Ordered from best to worst. */
public enum Verdict {
    ENOUGH,
    POSSIBLE_WITH_SAVINGS,
    NOT_ENOUGH;

    static Verdict of(long budget, MoneyRange price) {
        if (budget >= price.max()) {
            return ENOUGH;
        }
        return budget >= price.min() ? POSSIBLE_WITH_SAVINGS : NOT_ENOUGH;
    }

    boolean isBetterThan(Verdict other) {
        return compareTo(other) < 0;
    }

    @JsonValue
    public String code() {
        return name().toLowerCase(Locale.ROOT);
    }
}
