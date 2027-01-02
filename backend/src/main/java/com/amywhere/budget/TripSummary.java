package com.amywhere.budget;

import com.amywhere.common.MoneyRange;
import com.amywhere.common.WarningLevel;
import com.amywhere.flight.FareResponse;
import com.amywhere.visa.VisaRequirement;
import com.amywhere.visa.VisaSummary;
import java.time.LocalDate;

/** One trip on a card. {@code visa} is null without a supported citizenship. {@code
 * localFeesIncluded} is false if a mandatory fee is unknown. */
public record TripSummary(
        String destinationId,
        LocalDate departOn,
        LocalDate returnOn,
        int days,
        FareResponse fare,
        MoneyRange total,
        boolean visaCostIncluded,
        Boolean visaServiceFeeIncluded,
        Boolean insuranceCostIncluded,
        boolean localFeesIncluded,
        VisaInfo visa) {

    public record VisaInfo(VisaRequirement requirement, WarningLevel warningLevel) {
    }

    static TripSummary wholeTrip(TripCosts costs, MoneyRange total) {
        return of(costs, total, costs.includes(CostKind.VISA), costs.visaServiceFeeIncluded(),
                costs.insuranceCostIncluded(), costs.includes(CostKind.LOCAL_FEES));
    }

    /** {@code price} is the ticket price, so nothing else is included. */
    static TripSummary ticketOnly(TripCosts costs, MoneyRange price) {
        return of(costs, price, false, null, costs.insuranceMandatory() ? Boolean.FALSE : null, false);
    }

    private static TripSummary of(
            TripCosts costs, MoneyRange total, boolean visaIncluded, Boolean serviceFeeIncluded, Boolean insurance,
            boolean localFeesIncluded) {
        VisaSummary visa = costs.visa().value();
        return new TripSummary(
                costs.destination().getId(), costs.trip().departOn(), costs.trip().returnOn(), costs.trip().days(),
                FareResponse.from(costs.fare().value()), total, visaIncluded, serviceFeeIncluded, insurance,
                localFeesIncluded,
                visa == null ? null : new VisaInfo(visa.requirement(), visa.warningLevel()));
    }
}
