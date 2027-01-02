package com.amywhere.flight;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.amywhere.PostgresTestConfiguration;
import com.amywhere.common.ApiException;
import com.amywhere.common.ErrorCode;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** A zero cache time makes every test ask the (fake) source again. */
@SpringBootTest(properties = {"amywhere.fare.confirmed-for=0s", "amywhere.fare.marker=12345",
    "amywhere.content-location=classpath:/content-fixture/"})
@AutoConfigureMockMvc
@Import(PostgresTestConfiguration.class)
class FlightPriceApiTest {

    private static final Route BAKU_PARIS = new Route("BAK", "PAR");
    private static final MonthPair FEBRUARY = new MonthPair(YearMonth.of(2027, 2), YearMonth.of(2027, 2));

    @TestConfiguration(proxyBeanMethods = false)
    static class FixedClock {

        @Bean
        @Primary
        Clock fixedClock() {
            return Clock.fixed(Instant.parse("2027-01-31T10:00:00Z"), ZoneId.of("Asia/Baku"));
        }
    }

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JdbcTemplate jdbc;

    @MockitoBean
    private TravelpayoutsClient source;

    private final List<Fare> exactFares = new ArrayList<>();

    @BeforeEach
    void reset() {
        jdbc.update("DELETE FROM fare");
        jdbc.update("DELETE FROM fare_month");
        when(source.findByDates(any(), any(), any())).thenAnswer(call -> exactFares.stream()
                .filter(f -> f.departOn().equals(call.getArgument(1)) && f.returnOn().equals(call.getArgument(2)))
                .toList());
    }

    @Test
    void returnsTheCheapestRecentFareAndTheTicketLink() throws Exception {
        exact(fare("2027-02-10", 900, "2027-01-30"), fare("2027-02-10", 700, "2027-01-24"),
                fare("2027-02-10", 500, "2027-01-23"));   // 8 days old, too old to show

        request("2027-02-10", "2027-02-14")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fare.value.price.amount").value(700))
                .andExpect(jsonPath("$.fare.value.price.currency").value("AZN"))
                .andExpect(jsonPath("$.fare.value.foundAt").value("2027-01-24"))
                .andExpect(jsonPath("$.fare.value.outboundTransfers").value(1))
                .andExpect(jsonPath("$.fare.value.returnTransfers").value(0))
                .andExpect(jsonPath("$.fare.reason").value(nullValue()))
                .andExpect(jsonPath("$.deeplink").value("https://www.aviasales.com/search/BAK1002PAR14021?marker=12345"));
    }

    @Test
    void suggestsTheThreeCheapestConfirmedDatesNearby() throws Exception {
        months(fare("2027-02-10", 100, "2027-01-30"),   // the requested dates themselves
                fare("2027-02-05", 300, "2027-01-30"),
                fare("2027-02-20", 200, "2027-01-30"),   // gone when confirmed
                fare("2027-02-12", 400, "2027-01-30"),
                fare("2027-02-24", 500, "2027-01-30"),   // day 14, still allowed
                fare("2027-02-25", 50, "2027-01-30"),    // day 15
                fare("2027-02-06", 60, "2027-01-20"),    // too old
                new Fare(date("2027-02-08"), date("2027-02-13"), 70, 0, 0, date("2027-01-30")));   // other length
        exact(fare("2027-02-05", 310, "2027-01-31"), fare("2027-02-12", 290, "2027-01-31"),
                fare("2027-02-24", 500, "2027-01-30"));

        request("2027-02-10", "2027-02-14")
                .andExpect(jsonPath("$.fare.value").value(nullValue()))
                .andExpect(jsonPath("$.fare.reason").value("NO_FARE"))
                .andExpect(jsonPath("$.alternativeDates[*].departOn")
                        .value(contains("2027-02-12", "2027-02-05", "2027-02-24")))
                .andExpect(jsonPath("$.alternativeDates[*].price.amount").value(contains(290, 310, 500)));
    }

    /** Today is 31 January and the visa cutoff is 15 days, so 15 February is the first day in time. */
    @Test
    void putsDatesTooLateForAVisaLast() throws Exception {
        Fare[] fares = {fare("2027-02-05", 100, "2027-01-30"), fare("2027-02-14", 150, "2027-01-30"),
            fare("2027-02-15", 400, "2027-01-30"), fare("2027-02-20", 300, "2027-01-30")};
        months(fares);
        exact(fares);

        mvc.perform(get("/v1/destinations/paris/flight-price")
                        .param("departOn", "2027-02-10").param("returnOn", "2027-02-14").param("citizenship", "AZ"))
                .andExpect(jsonPath("$.alternativeDates[*].price.amount").value(contains(300, 400, 100)))
                .andExpect(jsonPath("$.alternativeDates[*].visaWarningLevel")
                        .value(contains("yellow", "yellow", "red")));
        request("2027-02-10", "2027-02-14")
                .andExpect(jsonPath("$.alternativeDates[*].price.amount").value(contains(100, 150, 300)))
                .andExpect(jsonPath("$.alternativeDates[0].visaWarningLevel").value(nullValue()));
    }

    /** Today is 31 January, so 31 December is the last day a trip can start. */
    @Test
    void neverSuggestsADepartureTooFarAhead() throws Exception {
        Fare[] fares = {fare("2027-12-31", 90, "2027-01-30"), fare("2028-01-01", 50, "2027-01-30")};
        when(source.findByMonths(eq(BAKU_PARIS), any())).thenReturn(List.of(fares));
        exact(fares);

        request("2027-12-28", "2028-01-01")
                .andExpect(jsonPath("$.alternativeDates[*].departOn").value(contains("2027-12-31")));
    }

    @Test
    void neverSuggestsAPastDeparture() throws Exception {
        when(source.findByMonths(eq(BAKU_PARIS), any())).thenReturn(List.of(fare("2027-01-30", 50, "2027-01-30")));
        exact(fare("2027-01-30", 50, "2027-01-30"));

        request("2027-02-01", "2027-02-05").andExpect(jsonPath("$.alternativeDates").isEmpty());
    }

    @Test
    void loadsAMonthOnlyOnceWhileItIsFresh() throws Exception {
        request("2027-02-15", "2027-02-16");
        request("2027-02-15", "2027-02-16");

        verify(source, times(1)).findByMonths(BAKU_PARIS, FEBRUARY);
    }

    @Test
    void fallsBackToTheStoredFareWhenTheSourceIsDown() throws Exception {
        exact(fare("2027-02-10", 700, "2027-01-30"));
        request("2027-02-10", "2027-02-14");

        when(source.findByDates(any(), any(), any())).thenThrow(new FareSourceException("down", null));

        request("2027-02-10", "2027-02-14")
                .andExpect(jsonPath("$.fare.value.price.amount").value(700))
                .andExpect(jsonPath("$.fare.value.foundAt").value("2027-01-30"));
        request("2027-02-11", "2027-02-15")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fare.reason").value("SOURCE_UNAVAILABLE"))
                .andExpect(jsonPath("$.deeplink").isNotEmpty())
                .andExpect(jsonPath("$.alternativeDates").isEmpty());
    }

    @Test
    void forgetsAStoredFareThatTheSourceNoLongerHas() throws Exception {
        exact(fare("2027-02-10", 700, "2027-01-30"));
        request("2027-02-10", "2027-02-14");
        exactFares.clear();
        request("2027-02-10", "2027-02-14").andExpect(jsonPath("$.fare.reason").value("NO_FARE"));

        when(source.findByDates(any(), any(), any())).thenThrow(new FareSourceException("down", null));
        request("2027-02-10", "2027-02-14").andExpect(jsonPath("$.fare.reason").value("SOURCE_UNAVAILABLE"));
    }

    @Test
    void stillAnswersWhenOnlyTheSuggestionsFail() throws Exception {
        exact(fare("2027-02-10", 700, "2027-01-30"));
        when(source.findByMonths(any(), any())).thenThrow(new FareSourceException("limit", null));

        request("2027-02-10", "2027-02-14")
                .andExpect(jsonPath("$.fare.value.price.amount").value(700))
                .andExpect(jsonPath("$.alternativeDates").isEmpty());
    }

    @ParameterizedTest
    @CsvSource({
        "paris,PAR,400,SAME_ORIGIN_AND_DESTINATION",
        "paris,par,400,SAME_ORIGIN_AND_DESTINATION",
        "paris,CDG,400,SAME_ORIGIN_AND_DESTINATION",
        "istanbul,saw,400,SAME_ORIGIN_AND_DESTINATION",
        "paris,B4K,400,INVALID_INPUT",
        "paris,BAKU,400,INVALID_INPUT",
        "nowhere,BAK,404,DESTINATION_NOT_FOUND"
    })
    void rejectsInvalidRoutesWithoutAskingTheSource(String id, String origin, int status, String code)
            throws Exception {
        mvc.perform(get("/v1/destinations/{id}/flight-price", id).param("origin", origin)
                        .param("departOn", "2027-02-10").param("returnOn", "2027-02-14"))
                .andExpect(status().is(status))
                .andExpect(jsonPath("$.code").value(code));
        verify(source, never()).findByDates(any(), any(), any());
    }

    /** Today is 31 January, so the last day 11 months ahead is 31 December. */
    @ParameterizedTest
    @CsvSource({
        "2027-12-31,2028-01-03,200",
        "2028-01-01,2028-01-03,400",
        "2029-05-10,2029-05-13,400",
        "+999999999-12-30,+999999999-12-31,400"
    })
    void rejectsDatesTooFarAheadForTheTicketLink(String departOn, String returnOn, int status) throws Exception {
        request(departOn, returnOn).andExpect(status().is(status))
                .andExpect(status == 200
                        ? jsonPath("$.deeplink").value("https://www.aviasales.com/search/BAK3112PAR03011?marker=12345")
                        : jsonPath("$.code").value("DATE_TOO_FAR"));
    }

    @Test
    void reportsAnOriginTheSourceDoesNotKnow() throws Exception {
        when(source.findByDates(any(), any(), any()))
                .thenThrow(ApiException.notFound(ErrorCode.ORIGIN_NOT_FOUND, "x"));

        mvc.perform(get("/v1/destinations/paris/flight-price?origin=XQX&departOn=2027-02-10&returnOn=2027-02-14"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ORIGIN_NOT_FOUND"));
    }

    private ResultActions request(String departOn, String returnOn) throws Exception {
        return mvc.perform(get("/v1/destinations/paris/flight-price")
                .param("departOn", departOn).param("returnOn", returnOn));
    }

    private void exact(Fare... fares) {
        exactFares.addAll(Arrays.asList(fares));
    }

    private void months(Fare... fares) {
        when(source.findByMonths(BAKU_PARIS, FEBRUARY)).thenReturn(List.of(fares));
    }

    private static Fare fare(String departOn, long price, String foundAt) {
        return new Fare(date(departOn), date(departOn).plusDays(4), price, 1, 0, date(foundAt));
    }

    private static LocalDate date(String value) {
        return LocalDate.parse(value);
    }
}
