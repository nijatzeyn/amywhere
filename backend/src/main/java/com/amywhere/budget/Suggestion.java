package com.amywhere.budget;

import com.amywhere.common.MoneyRange;
import com.fasterxml.jackson.annotation.JsonUnwrapped;

/** Another destination for the same days. In ticket-only mode the total is the ticket price. */
public record Suggestion(@JsonUnwrapped TripSummary trip, Verdict verdict, MoneyRange shortfall) {

    static Suggestion from(TripCosts costs, MoneyRange price, Budget budget) {
        TripSummary trip = budget.mode() == BudgetMode.WHOLE_TRIP
                ? TripSummary.wholeTrip(costs, price)
                : TripSummary.ticketOnly(costs, price);
        return new Suggestion(trip, budget.verdictFor(price), budget.shortfallFor(price));
    }
}
