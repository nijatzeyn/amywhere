package com.amywhere.common;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** The {@code amywhere.*} section of application.yml. */
@ConfigurationProperties("amywhere")
public record AmywhereProperties(
        String contentLocation,
        int maxTripDays,
        int maxMonthsAhead,
        int contentStaleAfterDays,
        int visaStaleAfterDays,
        List<String> supportedCitizenships,
        int exchangeRateMaxAgeDays) {
}
