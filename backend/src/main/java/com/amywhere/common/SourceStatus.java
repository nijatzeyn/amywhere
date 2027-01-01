package com.amywhere.common;

import com.fasterxml.jackson.annotation.JsonValue;
import java.util.Locale;

/** How sure we are of a fact. Declared from most to least certain. */
public enum SourceStatus {
    CONFIRMED,
    UNCONFIRMED,
    CONFLICTING;

    @JsonValue
    public String code() {
        return name().toLowerCase(Locale.ROOT);
    }
}
