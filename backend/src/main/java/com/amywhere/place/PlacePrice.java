package com.amywhere.place;

import com.amywhere.content.Source;
import jakarta.persistence.Embeddable;
import jakarta.persistence.Embedded;
import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Price during one period. A null date means no limit on that side, null amounts mean the price is
 * unknown, and zero means free.
 */
@Embeddable
public record PlacePrice(
        LocalDate validFrom,
        LocalDate validTo,
        BigDecimal minAmount,
        BigDecimal maxAmount,
        String currency,
        @Embedded Source source) {

    LocalDate firstDay() {
        return validFrom == null ? LocalDate.MIN : validFrom;
    }

    LocalDate lastDay() {
        return validTo == null ? LocalDate.MAX : validTo;
    }

    boolean overlaps(LocalDate from, LocalDate to) {
        return !firstDay().isAfter(to) && !lastDay().isBefore(from);
    }

    boolean isKnown() {
        return minAmount != null;
    }
}
