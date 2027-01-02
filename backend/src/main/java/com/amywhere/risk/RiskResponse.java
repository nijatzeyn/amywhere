package com.amywhere.risk;

import com.amywhere.common.AppLocale;
import com.amywhere.common.TripDates;
import com.amywhere.content.SourceInfo;
import com.fasterxml.jackson.annotation.JsonUnwrapped;
import java.time.LocalDate;
import java.util.List;

/**
 * {@code months} are the months of the trip it applies to. Both dates are null if the risk comes
 * back every year, and only {@code endsOn} if the end is not announced.
 */
public record RiskResponse(
        String id,
        RiskKind kind,
        List<Integer> months,
        LocalDate startsOn,
        LocalDate endsOn,
        String impact,
        String advice,
        @JsonUnwrapped SourceInfo source) {

    static RiskResponse from(Risk risk, TripDates trip, AppLocale locale, LocalDate staleBefore) {
        Risk.Text text = risk.texts().get(locale);
        return new RiskResponse(
                risk.id(), risk.kind(), risk.monthsDuring(trip), risk.startsOn(), risk.endsOn(),
                text.impact(), text.advice(), SourceInfo.of(risk.source(), staleBefore, locale));
    }
}
