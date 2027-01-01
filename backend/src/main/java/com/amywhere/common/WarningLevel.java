package com.amywhere.common;

import com.fasterxml.jackson.annotation.JsonValue;
import java.util.Locale;

/** Visa timing: yellow means less time than recommended, red means it is usually too late. */
public enum WarningLevel {
    NONE,
    YELLOW,
    RED;

    @JsonValue
    public String code() {
        return name().toLowerCase(Locale.ROOT);
    }
}
