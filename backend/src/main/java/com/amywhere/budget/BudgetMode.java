package com.amywhere.budget;

import com.fasterxml.jackson.annotation.JsonValue;

public enum BudgetMode {
    WHOLE_TRIP("wholeTrip"),
    TICKET_ONLY("ticketOnly");

    private final String code;

    BudgetMode(String code) {
        this.code = code;
    }

    @JsonValue
    public String code() {
        return code;
    }
}
