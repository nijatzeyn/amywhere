package com.amywhere.budget;

import com.amywhere.budget.BudgetRequest.RequestedBudget;
import com.amywhere.common.AppLocale;
import java.time.LocalDate;

/** Sent in the body for the same reason as {@link BudgetRequest}. {@code days} counts both travel days. */
record SurpriseRequest(
        String origin,
        RequestedBudget budget,
        Integer days,
        LocalDate departOn,
        String citizenship,
        AppLocale locale) {

    void validate() {
        BudgetRequest.require("budget", budget);
        budget.validate();
        BudgetRequest.require("days", days);
        BudgetRequest.require("departOn", departOn);
        BudgetRequest.require("locale", locale);
    }

    /** Hides the budget from logs. */
    @Override
    public String toString() {
        return "SurpriseRequest[]";
    }
}
