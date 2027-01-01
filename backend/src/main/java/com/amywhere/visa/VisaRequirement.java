package com.amywhere.visa;

import com.fasterxml.jackson.annotation.JsonValue;

public enum VisaRequirement {
    NONE("none"),
    E_VISA("eVisa"),
    VISA("visa");

    private final String code;

    VisaRequirement(String code) {
        this.code = code;
    }

    @JsonValue
    public String code() {
        return code;
    }
}
