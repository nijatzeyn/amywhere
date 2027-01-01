package com.amywhere.visa;

import com.amywhere.common.AmywhereProperties;
import com.amywhere.common.ApiException;
import com.amywhere.common.AppLocale;
import com.amywhere.common.ErrorCode;
import com.amywhere.common.Maybe;
import com.amywhere.common.Missing;
import com.amywhere.common.TripDates;
import com.amywhere.common.WarningLevel;
import com.amywhere.destination.DestinationService;
import com.amywhere.exchangerate.ExchangeRateService;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Optional;
import org.springframework.stereotype.Service;

@Service
public class VisaService {

    private final VisaRules rules;
    private final DestinationService destinations;
    private final ExchangeRateService exchangeRates;
    private final AmywhereProperties properties;
    private final Clock clock;

    VisaService(
            VisaRules rules,
            DestinationService destinations,
            ExchangeRateService exchangeRates,
            AmywhereProperties properties,
            Clock clock) {
        this.rules = rules;
        this.destinations = destinations;
        this.exchangeRates = exchangeRates;
        this.properties = properties;
        this.clock = clock;
    }

    Maybe<VisaResponse> getVisa(String destinationId, String citizenship, LocalDate departOn, AppLocale locale) {
        LocalDate today = LocalDate.now(clock);
        TripDates.of(departOn, departOn, today, properties.maxTripDays());
        String countryCode = destinations.get(destinationId).getCountryCode();
        checkFormat(citizenship);
        if (citizenship == null) {
            return Maybe.missing(Missing.CITIZENSHIP_REQUIRED);
        }
        if (!properties.supportedCitizenships().contains(citizenship)) {
            return Maybe.missing(Missing.CITIZENSHIP_UNSUPPORTED);
        }
        return rules.find(citizenship, countryCode)
                .map(rule -> Maybe.of(VisaResponse.from(
                        rule, departOn, today, today.minusDays(properties.visaStaleAfterDays()),
                        locale, exchangeRates.currentConverter())))
                .orElseGet(() -> Maybe.missing(Missing.NO_DATA));
    }

    /** Empty without a citizenship or a rule, because then there is nothing to warn about yet. */
    public Optional<WarningLevel> warningFor(String citizenship, String countryCode, LocalDate departOn) {
        checkFormat(citizenship);
        return citizenship == null
                ? Optional.empty()
                : rules.find(citizenship, countryCode)
                        .map(rule -> rule.warningFor(departOn, LocalDate.now(clock)));
    }

    private static void checkFormat(String citizenship) {
        if (citizenship != null && !citizenship.matches("[A-Z]{2}")) {
            throw ApiException.badRequest(
                    "citizenship", ErrorCode.INVALID_INPUT, "Citizenship must be a 2-letter country code");
        }
    }
}
