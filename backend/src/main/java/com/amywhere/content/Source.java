package com.amywhere.content;

import com.amywhere.common.SourceStatus;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import java.time.LocalDate;

/** Where a fact comes from and when somebody last checked it. */
@Embeddable
public record Source(String sourceUrl, LocalDate checkedAt, @Enumerated(EnumType.STRING) SourceStatus status) {
}
