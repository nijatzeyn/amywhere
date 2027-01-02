package com.amywhere.localfee;

import com.amywhere.common.AppLocale;
import com.amywhere.common.SourceStatus;
import com.amywhere.common.TripDates;
import com.amywhere.content.Source;
import com.fasterxml.jackson.annotation.JsonValue;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;

/**
 * A fee that is paid at the destination, such as a city tax. One fee can have several rows with
 * different dates.
 *
 * @param rate an amount or a percentage; null if the fee exists but its amount is unknown
 * @param maxNights the fee stops after this many nights; null if it does not
 * @param freeBelow cheaper nights are free; null if every night is charged
 */
public record LocalFee(
        String id,
        String destinationId,
        Obligation obligation,
        Unit unit,
        BigDecimal rate,
        String currency,
        Integer maxNights,
        BigDecimal freeBelow,
        LocalDate validFrom,
        LocalDate validTo,
        Source source,
        Map<AppLocale, Text> texts) {

    public record Text(String name, String reason, String appliesTo) {
    }

    public enum Obligation {
        MANDATORY("mandatory"),
        OPTIONAL("optional");

        private final String code;

        Obligation(String code) {
            this.code = code;
        }

        @JsonValue
        public String code() {
            return code;
        }
    }

    public enum Unit {
        PERSON_NIGHT("personNight"),
        ROOM_NIGHT("roomNight"),
        LODGING_PERCENT("lodgingPercent"),
        ONE_OFF("oneOff");

        private final String code;

        Unit(String code) {
            this.code = code;
        }

        @JsonValue
        public String code() {
            return code;
        }
    }

    public boolean isValidOn(LocalDate day) {
        return (validFrom == null || !day.isBefore(validFrom)) && (validTo == null || !day.isAfter(validTo));
    }

    /** True if the amount is known well enough to be part of a total. */
    public boolean hasReliableRate() {
        return rate != null && source.status() != SourceStatus.CONFLICTING;
    }

    /**
     * How many times one person pays it during a trip. The night limit counts from the first night of
     * the trip, also across a change of the rate. A mandatory one-off fee is paid on arrival.
     */
    public int timesCharged(TripDates trip) {
        if (unit == Unit.ONE_OFF) {
            boolean applies = obligation == Obligation.MANDATORY
                    ? isValidOn(trip.departOn())
                    : trip.dates().anyMatch(this::isValidOn);
            return applies ? 1 : 0;
        }
        int nights = maxNights == null ? trip.nights() : Math.min(trip.nights(), maxNights);
        return (int) trip.dates().limit(nights).filter(this::isValidOn).count();
    }

    boolean overlaps(LocalFee other) {
        return (validTo == null || other.validFrom == null || !other.validFrom.isAfter(validTo))
                && (other.validTo == null || validFrom == null || !validFrom.isAfter(other.validTo));
    }
}
