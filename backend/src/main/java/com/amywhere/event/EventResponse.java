package com.amywhere.event;

import com.amywhere.common.AppLocale;
import com.amywhere.common.SourceStatus;
import com.amywhere.common.TripDates;
import com.amywhere.content.SourceInfo;
import com.fasterxml.jackson.annotation.JsonUnwrapped;
import com.fasterxml.jackson.annotation.JsonValue;
import java.time.LocalDate;

/** {@code shiftDays} is negative if the event is before the trip, and 0 during the trip. */
public record EventResponse(
        String id,
        String name,
        String description,
        String note,
        LocalDate startsOn,
        LocalDate endsOn,
        Placement placement,
        int shiftDays,
        boolean dateConfirmed,
        @JsonUnwrapped SourceInfo source) {

    public enum Placement {
        DURING_TRIP("duringTrip"),
        IF_YOU_SHIFT("ifYouShift");

        private final String code;

        Placement(String code) {
            this.code = code;
        }

        @JsonValue
        public String code() {
            return code;
        }
    }

    static EventResponse from(Event event, TripDates trip, AppLocale locale, LocalDate staleBefore) {
        Event.Text text = event.texts().get(locale);
        int shiftDays = event.shiftDays(trip);
        return new EventResponse(
                event.id(), text.name(), text.description(), text.note(), event.startsOn(), event.endsOn(),
                shiftDays == 0 ? Placement.DURING_TRIP : Placement.IF_YOU_SHIFT, shiftDays,
                event.source().status() == SourceStatus.CONFIRMED,
                SourceInfo.of(event.source(), staleBefore, locale));
    }
}
