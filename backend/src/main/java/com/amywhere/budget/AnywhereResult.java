package com.amywhere.budget;

import com.amywhere.common.Maybe;
import com.amywhere.common.MoneyRange;
import com.amywhere.common.SourceStatus;
import com.amywhere.common.WarningLevel;
import com.amywhere.flight.FareResponse;
import com.amywhere.visa.VisaRequirement;
import java.time.LocalDate;
import java.util.List;

/** {@code popularitySource} is null if popularity is unknown or none of our cities is popular. */
record AnywhereResult(List<Item> items, PopularitySource popularitySource) {

    /**
     * {@code total} uses {@code fare}, the cheapest one, and is missing without it. {@code directFare}
     * is null if there is no flight without transfers. {@code isPopular} is null together with {@code
     * popularitySource}.
     */
    record Item(
            String destinationId,
            Maybe<FareResponse> fare,
            FareResponse directFare,
            Maybe<MoneyRange> total,
            boolean visaCostIncluded,
            Boolean visaServiceFeeIncluded,
            Boolean insuranceCostIncluded,
            boolean localFeesIncluded,
            Maybe<Visa> visa,
            Boolean isPopular) {
    }

    record Visa(VisaRequirement requirement, SourceStatus status, WarningLevel warningLevel) {
    }

    record PopularitySource(String name, String url, LocalDate checkedAt) {
    }
}
