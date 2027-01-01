package com.amywhere.budget;

import com.fasterxml.jackson.annotation.JsonValue;

public enum CostKind {
    TICKET("ticket"),
    VISA("visa"),
    INSURANCE("insurance"),
    LODGING("lodging"),
    FOOD("food"),
    TRANSPORT("transport"),
    LOCAL_FEES("localFees");

    private final String code;

    CostKind(String code) {
        this.code = code;
    }

    @JsonValue
    public String code() {
        return code;
    }
}
