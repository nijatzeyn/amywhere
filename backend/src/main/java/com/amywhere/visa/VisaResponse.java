package com.amywhere.visa;

import com.amywhere.common.AppLocale;
import com.amywhere.common.LocalMoney;
import com.amywhere.common.Money;
import com.amywhere.common.SourceStatus;
import com.amywhere.common.WarningLevel;
import com.amywhere.exchangerate.AznConverter;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;

/**
 * {@code status} is about the rule as a whole; {@code fieldStatuses} lists only the fields that are
 * less certain. {@code localFee} is the fee as the source states it, {@code fee} the same in manats.
 */
public record VisaResponse(
        VisaRequirement requirement,
        String type,
        String applyAt,
        String applyCountryCode,
        boolean appliesInOtherCountry,
        DayRange processingDays,
        Money fee,
        LocalMoney localFee,
        Money serviceFee,
        LocalMoney localServiceFee,
        Integer allowedStayDays,
        String passportValidity,
        String officialUrl,
        LocalDate applicationOpensAt,
        long daysLeft,
        int cutoffDays,
        int bufferDays,
        List<FieldStatus> fieldStatuses,
        List<String> notes,
        WarningLevel warningLevel,
        String sourceUrl,
        LocalDate checkedAt,
        SourceStatus status,
        @JsonProperty("isStale") boolean isStale,
        AppLocale contentLocale) {

    static VisaResponse from(
            VisaRule rule,
            LocalDate departOn,
            LocalDate today,
            LocalDate staleBefore,
            AppLocale locale,
            AznConverter converter) {
        AppLocale contentLocale = rule.contentLocale(locale);
        VisaText text = rule.texts().get(contentLocale);
        return new VisaResponse(
                rule.requirement(),
                text.type(),
                text.applyAt(),
                rule.applyCountryCode(),
                rule.applyCountryCode() != null && !rule.applyCountryCode().equals(rule.countryCode()),
                rule.processingDays(),
                inManats(rule.fee(), converter),
                rule.fee(),
                inManats(rule.serviceFee(), converter),
                rule.serviceFee(),
                rule.allowedStayDays(),
                text.passportValidity(),
                rule.officialUrl(),
                rule.opensAt(departOn, today),
                ChronoUnit.DAYS.between(today, departOn),
                rule.cutoffDays(),
                rule.bufferDays(),
                rule.fieldStatuses(),
                text.notes(),
                rule.warningFor(departOn, today),
                rule.source().sourceUrl(),
                rule.source().checkedAt(),
                rule.source().status(),
                rule.source().checkedAt().isBefore(staleBefore),
                contentLocale);
    }

    private static Money inManats(LocalMoney money, AznConverter converter) {
        if (money == null) {
            return null;
        }
        return converter.convert(money.amount(), money.amount(), money.currency())
                .map(range -> Money.azn(range.max()))
                .orElse(null);
    }
}
