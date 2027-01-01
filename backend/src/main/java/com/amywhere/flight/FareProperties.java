package com.amywhere.flight;

import java.time.Duration;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** The {@code amywhere.fare.*} section of application.yml. */
@ConfigurationProperties("amywhere.fare")
record FareProperties(
        String sourceUrl,
        String token,
        String marker,
        Duration confirmedFor,
        Duration monthRefresh,
        int maxAgeDays,
        int alternativeWindowDays,
        int maxAlternatives,
        boolean refreshEnabled,
        Duration refreshPause,
        int refreshMonths,
        List<String> refreshOrigins) {

    /** Keeps the token out of logs and error messages. */
    @Override
    public String toString() {
        return "FareProperties[sourceUrl=" + sourceUrl + "]";
    }
}
