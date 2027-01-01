package com.amywhere.budget;

import com.amywhere.common.Maybe;
import com.amywhere.common.MoneyRange;
import com.amywhere.common.TripDates;
import com.amywhere.destination.Destination;
import com.amywhere.flight.Fare;
import com.amywhere.visa.VisaSummary;
import java.util.List;
import java.util.Optional;

/** Everything one person pays for one trip. */
record TripCosts(
        Destination destination,
        TripDates trip,
        Maybe<Fare> fare,
        Maybe<VisaSummary> visa,
        boolean insuranceMandatory,
        List<CostComponent> components) {

    /**
     * Sum of the known components. Missing if a daily cost is unknown, because such a sum would
     * mislead. The other components can be left out: the answer says which ones are not included.
     */
    Maybe<MoneyRange> total() {
        for (CostKind kind : CostFileReader.DAILY_KINDS) {
            Maybe<MoneyRange> range = rangeOf(kind).orElseThrow();
            if (!range.isPresent()) {
                return range;
            }
        }
        return Maybe.of(components.stream()
                .filter(component -> component.range().isPresent())
                .map(component -> component.range().value())
                .reduce(MoneyRange.azn(0, 0), MoneyRange::plus));
    }

    boolean includes(CostKind kind) {
        return rangeOf(kind).filter(Maybe::isPresent).isPresent();
    }

    /** Null if insurance is not mandatory. */
    Boolean insuranceCostIncluded() {
        return insuranceMandatory ? includes(CostKind.INSURANCE) : null;
    }

    /** Null if there is no service fee, or if the visa cost is not included at all. */
    Boolean visaServiceFeeIncluded() {
        return includes(CostKind.VISA) ? visa.value().serviceFeeIncluded() : null;
    }

    private Optional<Maybe<MoneyRange>> rangeOf(CostKind kind) {
        return components.stream()
                .filter(component -> component.kind() == kind)
                .map(CostComponent::range)
                .findFirst();
    }
}
