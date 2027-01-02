package com.amywhere.localfee;

import com.amywhere.common.AppLocale;
import com.amywhere.common.MoneyRange;
import com.amywhere.common.TripDates;
import com.amywhere.content.SourceInfo;
import com.amywhere.exchangerate.AznConverter;
import com.fasterxml.jackson.annotation.JsonUnwrapped;
import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * {@code amount} is for the whole trip of one adult. It starts at 0 if cheap nights are free. It is
 * null if the fee is a share of the lodging price, if its rate is unknown, or without an exchange rate.
 */
public record LocalFeeResponse(
        String id,
        String name,
        String reason,
        String appliesTo,
        LocalFee.Obligation obligation,
        MoneyRange amount,
        boolean includedInTotal,
        Basis basis,
        @JsonUnwrapped SourceInfo source) {

    /** How the fee is calculated. {@code rate} is a percentage for {@code lodgingPercent}; it may be unknown. */
    public record Basis(
            LocalFee.Unit unit, BigDecimal rate, String currency, Integer maxNights, BigDecimal freeBelow) {
    }

    static LocalFeeResponse from(
            LocalFee fee,
            TripDates trip,
            boolean includedInTotal,
            AppLocale locale,
            AznConverter converter,
            LocalDate staleBefore) {
        LocalFee.Text text = fee.texts().get(locale);
        return new LocalFeeResponse(
                fee.id(), text.name(), text.reason(), text.appliesTo(), fee.obligation(),
                amount(fee, trip, converter), includedInTotal,
                new Basis(fee.unit(), fee.rate(), fee.currency(), fee.maxNights(), fee.freeBelow()),
                SourceInfo.of(fee.source(), staleBefore, locale));
    }

    private static MoneyRange amount(LocalFee fee, TripDates trip, AznConverter converter) {
        if (fee.unit() == LocalFee.Unit.LODGING_PERCENT || fee.rate() == null) {
            return null;
        }
        BigDecimal high = fee.rate().multiply(BigDecimal.valueOf(fee.timesCharged(trip)));
        BigDecimal low = fee.freeBelow() == null ? high : BigDecimal.ZERO;
        return converter.convert(low, high, fee.currency()).orElse(null);
    }
}
