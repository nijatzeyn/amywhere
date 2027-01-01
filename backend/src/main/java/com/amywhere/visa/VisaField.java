package com.amywhere.visa;

import com.fasterxml.jackson.annotation.JsonValue;

/** Parts of a visa rule whose certainty can differ from the rule itself. */
public enum VisaField {
    FEE("fee"),
    SERVICE_FEE("serviceFee"),
    PROCESSING_DAYS("processingDays"),
    APPLY_AT("applyAt"),
    ALLOWED_STAY_DAYS("allowedStayDays"),
    PASSPORT_VALIDITY("passportValidity"),
    APPLICATION_OPENS_AT("applicationOpensAt"),
    INSURANCE("insurance"),
    NOTES("notes");

    private final String code;

    VisaField(String code) {
        this.code = code;
    }

    @JsonValue
    public String code() {
        return code;
    }
}
