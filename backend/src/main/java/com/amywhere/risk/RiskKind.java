package com.amywhere.risk;

import com.fasterxml.jackson.annotation.JsonValue;

public enum RiskKind {
    FLOOD("flood"),
    HEAVY_RAIN("heavyRain"),
    CROWDS("crowds"),
    CLOSURE("closure"),
    OTHER("other");

    private final String code;

    RiskKind(String code) {
        this.code = code;
    }

    @JsonValue
    public String code() {
        return code;
    }
}
