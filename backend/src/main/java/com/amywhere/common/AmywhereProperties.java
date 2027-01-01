package com.amywhere.common;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** The {@code amywhere.*} section of application.yml. */
@ConfigurationProperties("amywhere")
public record AmywhereProperties(
        String contentLocation, int maxTripDays, int contentStaleAfterDays, int exchangeRateMaxAgeDays) {
}
