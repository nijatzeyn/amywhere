package com.amywhere.budget;

import com.amywhere.common.MoneyRange;
import com.amywhere.common.WarningLevel;
import com.amywhere.flight.FareResponse;
import com.amywhere.visa.VisaRequirement;
import java.time.LocalDate;

/** Another destination for the same days. In ticket-only mode {@code total} is the ticket price. */
public record Suggestion(
        String destinationId,
        LocalDate departOn,
        LocalDate returnOn,
        int days,
        FareResponse fare,
        MoneyRange total,
        boolean visaCostIncluded,
        Boolean visaServiceFeeIncluded,
        Boolean insuranceCostIncluded,
        VisaInfo visa,
        Verdict verdict,
        MoneyRange shortfall) {

    public record VisaInfo(VisaRequirement requirement, WarningLevel warningLevel) {
    }

    static Suggestion from(TripCosts costs, MoneyRange price, Budget budget) {
        boolean wholeTrip = budget.mode() == BudgetMode.WHOLE_TRIP;
        return new Suggestion(
                costs.destination().getId(),
                costs.trip().departOn(),
                costs.trip().returnOn(),
                costs.trip().days(),
                FareResponse.from(costs.fare().value()),
                price,
                wholeTrip && costs.includes(CostKind.VISA),
                wholeTrip ? costs.visaServiceFeeIncluded() : null,
                wholeTrip || !costs.insuranceMandatory() ? costs.insuranceCostIncluded() : Boolean.FALSE,
                new VisaInfo(costs.visa().value().requirement(), costs.visa().value().warningLevel()),
                budget.verdictFor(price),
                budget.shortfallFor(price));
    }
}
