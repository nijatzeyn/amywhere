package com.amywhere.content;

import com.amywhere.common.AppLocale;
import com.amywhere.common.SourceStatus;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.LocalDate;

/** The source fields that every checked fact in an answer has. */
public record SourceInfo(
        String sourceUrl,
        LocalDate checkedAt,
        SourceStatus status,
        @JsonProperty("isStale") boolean isStale,
        AppLocale contentLocale) {

    public static SourceInfo of(Source source, LocalDate staleBefore, AppLocale locale) {
        return new SourceInfo(source.sourceUrl(), source.checkedAt(), source.status(),
                source.checkedAt().isBefore(staleBefore), locale);
    }
}
