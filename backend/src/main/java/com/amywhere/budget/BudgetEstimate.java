package com.amywhere.budget;

import com.amywhere.common.Maybe;
import com.amywhere.common.Money;
import com.amywhere.common.MoneyRange;
import java.util.List;

/**
 * {@code verdict} is null if there is no budget, or if a cost needed to judge it is unknown.
 * Savings are only searched when the budget is not clearly enough, suggestions also when the chosen
 * destination has no ticket price.
 */
public record BudgetEstimate(
        List<CostComponent> components,
        Maybe<MoneyRange> total,
        boolean ticketIncluded,
        boolean visaCostIncluded,
        Boolean visaServiceFeeIncluded,
        Boolean insuranceCostIncluded,
        Verdict verdict,
        Money ticketShortfall,
        MoneyRange tripShortfall,
        List<Saving> savings,
        SuggestionFinder.Type suggestionsType,
        List<Suggestion> suggestions) {

    static BudgetEstimate withoutVerdict(TripCosts costs) {
        return withoutVerdict(costs, SuggestionFinder.Suggestions.none());
    }

    static BudgetEstimate withoutVerdict(TripCosts costs, SuggestionFinder.Suggestions suggestions) {
        return of(costs, null, null, null, List.of(), suggestions);
    }

    static BudgetEstimate of(
            TripCosts costs,
            Verdict verdict,
            Money ticketShortfall,
            MoneyRange tripShortfall,
            List<Saving> savings,
            SuggestionFinder.Suggestions suggestions) {
        return new BudgetEstimate(
                costs.components(), costs.total(),
                costs.includes(CostKind.TICKET), costs.includes(CostKind.VISA),
                costs.visaServiceFeeIncluded(), costs.insuranceCostIncluded(),
                verdict, ticketShortfall, tripShortfall,
                savings, suggestions.type(), suggestions.items());
    }
}
