package com.amywhere.budget;

import com.amywhere.content.Source;
import java.math.BigDecimal;
import java.util.Locale;

/** What one source says about one person: per night for lodging, per day for food and transport. */
record DailyCost(CostKind kind, Level level, BigDecimal amount, String currency, Source source) {

    /** Low is the thrifty traveller (hostel bed), high the average one (a whole mid-range room). */
    enum Level {
        LOW,
        HIGH;

        String code() {
            return name().toLowerCase(Locale.ROOT);
        }
    }
}
