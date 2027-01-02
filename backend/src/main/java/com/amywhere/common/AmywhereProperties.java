package com.amywhere.common;

import java.time.LocalDate;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** The {@code amywhere.*} section of application.yml. */
@ConfigurationProperties("amywhere")
public record AmywhereProperties(
        String contentLocation,
        int maxTripDays,
        int maxMonthsAhead,
        int contentStaleAfterDays,
        int eventWindowDays,
        int visaStaleAfterDays,
        List<String> supportedCitizenships,
        int exchangeRateMaxAgeDays) {

    public LocalDate latestDeparture(LocalDate today) {
        return today.plusMonths(maxMonthsAhead);
    }
}
