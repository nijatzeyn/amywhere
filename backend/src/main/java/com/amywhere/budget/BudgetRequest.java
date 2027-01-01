package com.amywhere.budget;

import com.amywhere.common.ApiException;
import com.amywhere.common.ErrorCode;
import java.math.BigDecimal;
import java.time.LocalDate;

/** Sent in the body, never in the URL, so that the budget does not end up in access logs. */
public record BudgetRequest(
        String origin,
        String destinationId,
        LocalDate departOn,
        LocalDate returnOn,
        RequestedBudget budget,
        BudgetMode mode,
        String citizenship) {

    /** Takes a decimal, because a whole number type would silently cut 300.50 to 300. */
    public record RequestedBudget(BigDecimal amount, String currency) {

        private void validate() {
            require("budget", amount);
            if (amount.signum() <= 0) {
                throw ApiException.badRequest("budget", ErrorCode.BUDGET_NOT_POSITIVE, "Budget must be positive");
            }
            if (!"AZN".equals(currency)) {
                throw ApiException.badRequest("budget", ErrorCode.INVALID_INPUT, "Budget must be in AZN");
            }
            wholeManats();
        }

        long wholeManats() {
            try {
                return amount.longValueExact();
            } catch (ArithmeticException e) {
                throw ApiException.badRequest("budget", ErrorCode.INVALID_INPUT, "Budget must be in whole manats");
            }
        }

        /** Hides the amount from logs. */
        @Override
        public String toString() {
            return "RequestedBudget[]";
        }
    }

    void validate() {
        require("destinationId", destinationId);
        require("departOn", departOn);
        require("returnOn", returnOn);
        require("mode", mode);
        if (budget != null) {
            budget.validate();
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
