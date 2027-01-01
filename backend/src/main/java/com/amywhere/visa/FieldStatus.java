package com.amywhere.visa;

import com.fasterxml.jackson.annotation.JsonValue;
import java.util.Locale;

public record FieldStatus(VisaField field, Level status) {

    public enum Level {
        CONFLICTING,
        UNCONFIRMED,
        MISSING;

        @JsonValue
        public String code() {
            return name().toLowerCase(Locale.ROOT);
        }
    }
}
