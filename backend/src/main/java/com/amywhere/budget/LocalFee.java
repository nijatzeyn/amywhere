package com.amywhere.budget;

import com.amywhere.content.Source;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Locale;

/**
 * A mandatory fee that is paid at the destination, such as a city tax. One fee can have several rows
 * with different dates.
 *
 * @param rate an amount or a percentage; null if the fee exists but its amount is unknown
 * @param maxNights the fee stops after this many nights; null if it does not
 * @param freeBelow cheaper nights are free; null if every night is charged
 */
record LocalFee(
        String name,
        Unit unit,
        BigDecimal rate,
        String currency,
        Integer maxNights,
        BigDecimal freeBelow,
        LocalDate validFrom,
        LocalDate validTo,
        Source source) {

    enum Unit {
        PERSON_NIGHT("personNight"),
        ROOM_NIGHT("roomNight"),
        LODGING_PERCENT("lodgingPercent");

        private final String code;

        Unit(String code) {
            this.code = code;
        }

        String code() {
            return code;
        }
    }

    boolean isValidOn(LocalDate night) {
        return (validFrom == null || !night.isBefore(validFrom)) && (validTo == null || !night.isAfter(validTo));
    }

    boolean overlaps(LocalFee other) {
        return (validTo == null || other.validFrom == null || !other.validFrom.isAfter(validTo))
                && (other.validTo == null || validFrom == null || !validFrom.isAfter(other.validTo));
    }
}
