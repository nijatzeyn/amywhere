package com.amywhere.common;

import com.fasterxml.jackson.annotation.JsonValue;
import java.util.Arrays;

/** Languages the product supports. The wire format is the lowercase code, e.g. {@code az}. */
public enum AppLocale {
    AZ("az"),
    RU("ru"),
    EN("en"),
    TR("tr");

    private final String code;

    AppLocale(String code) {
        this.code = code;
    }

    @JsonValue
    public String code() {
        return code;
    }

    public static AppLocale fromCode(String code) {
        return Arrays.stream(values())
                .filter(locale -> locale.code.equals(code))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Unsupported locale"));
    }
}
