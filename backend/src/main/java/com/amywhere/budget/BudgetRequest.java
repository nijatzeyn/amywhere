package com.amywhere.budget;

import com.amywhere.common.ApiException;
import com.amywhere.common.ErrorCode;
import com.amywhere.common.Money;
import java.time.LocalDate;

/** Sent in the body, never in the URL, so that the budget does not end up in access logs. */
public record BudgetRequest(
        String origin,
        String destinationId,
        LocalDate departOn,
        LocalDate returnOn,
        Money budget,
        BudgetMode mode,
        String citizenship) {

    void validate() {
        require("destinationId", destinationId);
        require("departOn", departOn);
        require("returnOn", returnOn);
        require("mode", mode);
        if (budget != null && budget.amount() <= 0) {
            throw ApiException.badRequest("budget", ErrorCode.BUDGET_NOT_POSITIVE, "Budget must be positive");
        }
        if (budget != null && !"AZN".equals(budget.currency())) {
            throw ApiException.badRequest("budget", ErrorCode.INVALID_INPUT, "Budget must be in AZN");
        }
    }

    private static void require(String field, Object value) {
        if (value == null) {
            throw ApiException.badRequest(field, ErrorCode.INVALID_INPUT, "Required field is missing");
        }
    }

    /** Hides the budget from logs. */
    @Override
    public String toString() {
        return "BudgetRequest[destinationId=" + destinationId + "]";
    }
}
