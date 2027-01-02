package com.amywhere.budget;

import java.util.Set;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** The {@code amywhere.budget.*} section of application.yml. */
@ConfigurationProperties("amywhere.budget")
record BudgetProperties(
        int nearLimitPercent,
        int sourcesDifferPercent,
        int maxSuggestions,
        int maxSurpriseResults,
        int maxFewerNights,
        Set<String> mandatoryInsuranceCountries) {
}
