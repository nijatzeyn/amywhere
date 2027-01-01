package com.amywhere.place;

import com.fasterxml.jackson.annotation.JsonValue;

public enum PlaceKind {
    FAMOUS("famous"),
    HIDDEN_GEM("hiddenGem");

    private final String code;

    PlaceKind(String code) {
        this.code = code;
    }

    @JsonValue
    public String code() {
        return code;
    }
}
