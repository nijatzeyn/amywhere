package com.amywhere.localfee;

import com.amywhere.common.AppLocale;
import com.amywhere.common.LocalMoney;
import com.amywhere.common.MoneyRange;
import com.amywhere.content.SourceInfo;
import com.amywhere.exchangerate.AznConverter;
import com.fasterxml.jackson.annotation.JsonUnwrapped;
import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * The price of one unit, not of the whole trip. {@code percent} is set for a share of the lodging
 * price, {@code localAmount} for every other unit; both are null if the amount is unknown. {@code
 * amount} is the same in manats and also null without an exchange rate.
 */
public record LocalFeeResponse(
        String id,
        String name,
        String reason,
        String appliesTo,
        LocalFee.Obligation obligation,
        LocalFee.Unit unit,
        BigDecimal percent,
        LocalMoney localAmount,
        MoneyRange amount,
        Integer maxNights,
        LocalMoney freeBelow,
        LocalDate validFrom,
        LocalDate validTo,
        boolean includedInTotal,
        @JsonUnwrapped SourceInfo source) {

    static LocalFeeResponse from(
            LocalFee fee, boolean includedInTotal, AppLocale locale, AznConverter converter, LocalDate staleBefore) {
        LocalFee.Text text = fee.texts().get(locale);
        boolean isPercent = fee.unit() == LocalFee.Unit.LODGING_PERCENT;
        LocalMoney localAmount =
                isPercent || fee.rate() == null ? null : new LocalMoney(fee.rate(), fee.currency());
        return new LocalFeeResponse(
                fee.id(), text.name(), text.reason(), text.appliesTo(), fee.obligation(), fee.unit(),
                isPercent ? fee.rate() : null,
                localAmount,
                localAmount == null ? null
                        : converter.convert(fee.rate(), fee.rate(), fee.currency()).orElse(null),
                fee.maxNights(),
                fee.freeBelow() == null ? null : new LocalMoney(fee.freeBelow(), fee.currency()),
                fee.validFrom(), fee.validTo(), includedInTotal,
                SourceInfo.of(fee.source(), staleBefore, locale));
    }
}
