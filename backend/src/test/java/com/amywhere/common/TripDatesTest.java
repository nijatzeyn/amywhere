package com.amywhere.common;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class TripDatesTest {

    private static final LocalDate TODAY = LocalDate.parse("2027-01-01");
    private static final AmywhereProperties LIMITS = new AmywhereProperties("", 30, 11, 0, 0, 0, List.of(), 0);

    @ParameterizedTest
    @CsvSource({"2027-01-01,2027-01-01", "2027-01-05,2027-01-09", "2027-01-01,2027-01-30", "2027-12-01,2027-12-05"})
    void acceptsTodaySameDayAndThirtyDays(LocalDate departOn, LocalDate returnOn) {
        assertThat(TripDates.of(departOn, returnOn, TODAY, LIMITS)).isEqualTo(new TripDates(departOn, returnOn));
    }

    @ParameterizedTest
    @CsvSource({
        "2026-12-31,2027-01-05,DATE_IN_PAST,departOn",
        "2027-12-02,2027-12-05,DATE_TOO_FAR,departOn",
        "2027-01-05,2027-01-04,RETURN_BEFORE_DEPARTURE,returnOn",
        "2027-01-01,2027-01-31,TRIP_TOO_LONG,returnOn"
    })
    void rejectsInvalidDates(LocalDate departOn, LocalDate returnOn, ErrorCode code, String field) {
        assertThatExceptionOfType(ApiException.class)
                .isThrownBy(() -> TripDates.of(departOn, returnOn, TODAY, LIMITS))
                .satisfies(e -> {
                    assertThat(e.body().code()).isEqualTo(code);
                    assertThat(e.body().fields()).containsOnlyKeys(field);
                });
    }
}
