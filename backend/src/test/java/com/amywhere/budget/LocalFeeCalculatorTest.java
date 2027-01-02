package com.amywhere.budget;

import static org.assertj.core.api.Assertions.assertThat;

import com.amywhere.budget.LocalFeeCalculator.NightPrices;
import com.amywhere.common.Maybe;
import com.amywhere.common.Missing;
import com.amywhere.common.MoneyRange;
import com.amywhere.common.SourceStatus;
import com.amywhere.common.TripDates;
import com.amywhere.content.Source;
import com.amywhere.exchangerate.AznConverter;
import com.amywhere.localfee.LocalFee;
import com.amywhere.localfee.LocalFee.Obligation;
import com.amywhere.localfee.LocalFee.Unit;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** A hostel night costs 40 AZN, a hotel night 200 AZN, and 1 EUR is 2 AZN. */
class LocalFeeCalculatorTest {

    private static final NightPrices PRICES = new NightPrices(new BigDecimal("40"), new BigDecimal("200"));
    private static final TripDates THREE_NIGHTS = trip("2027-03-10", "2027-03-13");

    private final AznConverter converter = new AznConverter(Map.of("EUR", new BigDecimal("2")));

    @Test
    void chargesTheSameAmountForBothEnds() {
        assertThat(range(THREE_NIGHTS, fee(Unit.PERSON_NIGHT, "5.5"))).isEqualTo(azn(33, 33));
    }

    @Test
    void takesThePercentageFromTheOwnPriceOfEachEnd() {
        assertThat(range(THREE_NIGHTS, fee(Unit.LODGING_PERCENT, "7.5"))).isEqualTo(azn(9, 45));
    }

    @Test
    void stopsAfterTheLastChargedNight() {
        assertThat(range(THREE_NIGHTS, with("Tax", Unit.ROOM_NIGHT, "5", 2, null, null, null))).isEqualTo(azn(20, 20));
    }

    @Test
    void chargesOnlyNightsThatReachTheLimit() {
        assertThat(range(THREE_NIGHTS, with("Tax", Unit.LODGING_PERCENT, "3", null, "100", null, null)))
                .isEqualTo(azn(0, 18));   // 100 EUR is exactly the price of the hotel night
    }

    @Test
    void usesTheRateOfEachNight() {
        assertThat(range(trip("2027-03-30", "2027-04-02"),
                with("Tax", Unit.ROOM_NIGHT, "1", null, null, null, "2027-03-31"),
                with("Tax", Unit.ROOM_NIGHT, "10", null, null, "2027-04-01", null))).isEqualTo(azn(24, 24));
    }

    @Test
    void addsUpDifferentFees() {
        assertThat(range(THREE_NIGHTS, fee(Unit.ROOM_NIGHT, "1"),
                with("Other", Unit.ROOM_NIGHT, "2", null, null, null, null))).isEqualTo(azn(18, 18));
    }

    @Test
    void chargesAOneOffFeeOnce() {
        assertThat(range(THREE_NIGHTS, fee(Unit.ONE_OFF, "10"))).isEqualTo(azn(20, 20));
        assertThat(range(trip("2027-03-10", "2027-03-10"), fee(Unit.ONE_OFF, "10"))).isEqualTo(azn(20, 20));
    }

    @Test
    void chargesNoNightlyFeeForADayTrip() {
        assertThat(range(trip("2027-03-10", "2027-03-10"), fee(Unit.ROOM_NIGHT, "10"))).isEqualTo(azn(0, 0));
    }

    @Test
    void knowsNoFeeFromAnUnknownFee() {
        assertThat(range(THREE_NIGHTS, fee(Unit.ROOM_NIGHT, "0"))).isEqualTo(azn(0, 0));
        assertThat(range(THREE_NIGHTS)).isEqualTo(Maybe.missing(Missing.NO_DATA));
        assertThat(range(THREE_NIGHTS, fee(Unit.ROOM_NIGHT, null))).isEqualTo(Maybe.missing(Missing.NO_DATA));
    }

    @Test
    void leavesFeesOutIfOneNightHasNoRate() {
        assertThat(range(THREE_NIGHTS, with("Tax", Unit.ROOM_NIGHT, "5", null, null, null, "2027-03-11")))
                .isEqualTo(Maybe.missing(Missing.NO_DATA));
    }

    @Test
    void leavesConflictingFeesOut() {
        LocalFee conflicting = new LocalFee("tax", "rome", Obligation.MANDATORY, Unit.ROOM_NIGHT, BigDecimal.ONE,
                "EUR", null, null, null, null, source(SourceStatus.CONFLICTING), Map.of());
        assertThat(range(THREE_NIGHTS, conflicting)).isEqualTo(Maybe.missing(Missing.NO_DATA));
    }

    @Test
    void saysThatTheExchangeRateIsMissing() {
        LocalFee dollars = new LocalFee("tax", "rome", Obligation.MANDATORY, Unit.ROOM_NIGHT, BigDecimal.ONE,
                "USD", null, null, null, null, source(SourceStatus.CONFIRMED), Map.of());
        assertThat(range(THREE_NIGHTS, dollars)).isEqualTo(Maybe.missing(Missing.SOURCE_UNAVAILABLE));
    }

    private Maybe<MoneyRange> range(TripDates trip, LocalFee... fees) {
        return LocalFeeCalculator.calculate(List.of(fees), trip, PRICES, converter).range();
    }

    private static LocalFee fee(Unit unit, String rate) {
        return with("Tax", unit, rate, null, null, null, null);
    }

    private static LocalFee with(
            String name, Unit unit, String rate, Integer maxNights, String freeBelow, String from, String to) {
        return new LocalFee(
                name, "rome", Obligation.MANDATORY, unit, rate == null ? null : new BigDecimal(rate), "EUR", maxNights,
                freeBelow == null ? null : new BigDecimal(freeBelow),
                from == null ? null : LocalDate.parse(from), to == null ? null : LocalDate.parse(to),
                source(SourceStatus.CONFIRMED), Map.of());
    }

    private static Source source(SourceStatus status) {
        return new Source("https://example.com", LocalDate.parse("2026-12-30"), status);
    }

    private static Maybe<MoneyRange> azn(long min, long max) {
        return Maybe.of(MoneyRange.azn(min, max));
    }

    private static TripDates trip(String departOn, String returnOn) {
        return new TripDates(LocalDate.parse(departOn), LocalDate.parse(returnOn));
    }
}
