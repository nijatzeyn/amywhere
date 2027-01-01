package com.amywhere.budget;

import com.amywhere.common.Maybe;
import com.amywhere.common.MoneyRange;

/** The amount a person has, and what it has to pay for. */
record Budget(long amount, BudgetMode mode, int nearLimitPercent) {

    /** The price this budget is compared with. Missing if it cannot be judged honestly. */
    Maybe<MoneyRange> priceOf(TripCosts costs) {
        if (!costs.fare().isPresent()) {
            return Maybe.missing(costs.fare().reason());
        }
        if (mode == BudgetMode.TICKET_ONLY) {
            return costs.fare().map(fare -> MoneyRange.azn(fare.priceAzn(), fare.priceAzn()));
        }
        Maybe<MoneyRange> visaCost = costs.components().stream()
                .filter(component -> component.kind() == CostKind.VISA)
                .findFirst().orElseThrow().range();
        return visaCost.isPresent() ? costs.total() : visaCost;
    }

    Verdict verdictFor(MoneyRange price) {
        return Verdict.of(amount, price);
    }

    /** What is missing; null if the budget is enough. The low end is 0 if thrift alone can help. */
    MoneyRange shortfallFor(MoneyRange price) {
        return amount >= price.max()
                ? null
                : MoneyRange.azn(Math.max(0, price.min() - amount), price.max() - amount);
    }

    /** Trips that cost much more than the budget are not worth suggesting. */
    boolean isNear(MoneyRange price) {
        return verdictFor(price) != Verdict.NOT_ENOUGH
                || (price.max() - amount) * 100 <= (double) amount * nearLimitPercent;
    }
}
