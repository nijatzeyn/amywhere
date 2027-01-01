package com.amywhere.visa;

import static org.assertj.core.api.Assertions.assertThat;

import com.amywhere.common.WarningLevel;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class VisaRuleTest {

    private static final LocalDate TODAY = LocalDate.parse("2027-01-01");

    @ParameterizedTest
    @CsvSource({
        "15,60,2027-01-15,RED",       // 14 days left
        "15,60,2027-01-16,YELLOW",    // exactly the cutoff
        "15,60,2027-03-01,YELLOW",    // 59 days left
        "15,60,2027-03-02,NONE",      // exactly the buffer
        "0,0,2027-01-01,NONE"         // visa-free, leaving today
    })
    void warnsByDaysLeft(int cutoff, int buffer, LocalDate departOn, WarningLevel expected) {
        assertThat(rule(cutoff, buffer, null).warningFor(departOn, TODAY)).isEqualTo(expected);
    }

    @ParameterizedTest
    @CsvSource({
        "6,2027-07-02,2027-01-02",
        "6,2027-07-01,",              // opens today, nothing to wait for
        "6,2027-08-31,2027-02-28",    // no 31 February
        "3,2027-07-02,2027-04-02",
        ",2027-07-02,"
    })
    void tellsWhenApplicationsOpen(Integer months, LocalDate departOn, LocalDate expected) {
        assertThat(rule(15, 60, months).opensAt(departOn, TODAY)).isEqualTo(expected);
    }

    private static VisaRule rule(int cutoffDays, int bufferDays, Integer opensMonthsBefore) {
        return new VisaRule("AZ", "FR", VisaRequirement.VISA, "FR", null, null, null, null, "https://example.com",
                cutoffDays, bufferDays, opensMonthsBefore, null, List.of(), Map.of());
    }
}
