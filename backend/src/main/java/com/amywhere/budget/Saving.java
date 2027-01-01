package com.amywhere.budget;

import com.amywhere.common.Money;
import com.amywhere.common.MoneyRange;
import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.LocalDate;
import java.util.List;

/** A cheaper version of the same trip: one or two changes, the new price and the difference. */
public record Saving(List<Change> changes, MoneyRange total, Money saved) {

    /** {@code kind} tells which of the other fields are present. */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Change(
            String kind, LocalDate departOn, LocalDate returnOn, Integer nights, MoneyRange lodging) {

        static Change otherDates(LocalDate departOn, LocalDate returnOn) {
            return new Change("otherDates", departOn, returnOn, null, null);
        }

        static Change fewerNights(int nights) {
            return new Change("fewerNights", null, null, nights, null);
        }

        static Change cheaperStay(MoneyRange lodging) {
            return new Change("cheaperStay", null, null, null, lodging);
        }
    }
}
