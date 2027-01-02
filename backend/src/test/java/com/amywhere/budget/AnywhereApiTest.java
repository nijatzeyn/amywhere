package com.amywhere.budget;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.amywhere.PostgresTestConfiguration;
import com.amywhere.common.ApiException;
import com.amywhere.common.ErrorCode;
import com.amywhere.common.Maybe;
import com.amywhere.common.Missing;
import com.amywhere.common.TripDates;
import com.amywhere.exchangerate.ExchangeRate;
import com.amywhere.exchangerate.ExchangeRateRepository;
import com.amywhere.flight.Fare;
import com.amywhere.flight.FareQuote;
import com.amywhere.flight.FareService;
import com.amywhere.flight.PopularDirections;
import com.amywhere.flight.Route;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Optional;
import java.util.Set;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.ResultMatcher;

/** Today is 1 January 2027. Costs are those of content-fixture. */
@SpringBootTest(properties = "amywhere.content-location=classpath:/content-fixture/")
@AutoConfigureMockMvc
@Import(PostgresTestConfiguration.class)
class AnywhereApiTest {

    @TestConfiguration(proxyBeanMethods = false)
    static class FixedClock {

        @Bean
        @Primary
        Clock fixedClock() {
            return Clock.fixed(Instant.parse("2027-01-01T10:00:00Z"), ZoneId.of("Asia/Baku"));
        }
    }

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ExchangeRateRepository rates;

    @MockitoBean
    private FareService fares;

    @MockitoBean
    private PopularDirections popular;

    @BeforeEach
    void setUp() {
        rates.deleteAll();
        rates.save(new ExchangeRate("EUR", LocalDate.parse("2027-01-01"), new BigDecimal("2")));
        when(fares.quote(any(), any())).thenReturn(new FareQuote(Maybe.missing(Missing.NO_FARE), null));
        when(popular.from(any())).thenReturn(Optional.empty());
    }

    @Test
    void returnsEveryCityWithFaresTotalAndVisa() throws Exception {
        TripDates trip = new TripDates(LocalDate.parse("2027-03-10"), LocalDate.parse("2027-03-13"));
        Fare cheapest = new Fare(trip.departOn(), trip.returnOn(), 300, 1, 0, LocalDate.parse("2026-12-31"));
        Fare direct = new Fare(trip.departOn(), trip.returnOn(), 400, 0, 0, LocalDate.parse("2026-12-31"));
        when(fares.quote(new Route("BAK", "IST"), trip)).thenReturn(new FareQuote(Maybe.of(cheapest), direct));
        when(fares.quote(new Route("BAK", "PAR"), trip))
                .thenReturn(new FareQuote(Maybe.missing(Missing.SOURCE_UNAVAILABLE), null));
        fare("TYO", "2027-03-10", "2027-03-13", 900);

        anywhere("BAK", "AZ")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(14)))
                .andExpect(city("istanbul", "fare.value.price.amount", 300))
                .andExpect(city("istanbul", "directFare.price.amount", 400))
                .andExpect(city("istanbul", "total.value.max", 620))
                .andExpect(city("istanbul", "visa.value.requirement", "none"))
                .andExpect(city("istanbul", "visaCostIncluded", true))
                .andExpect(city("istanbul", "isPopular", null))
                .andExpect(city("paris", "fare.reason", "SOURCE_UNAVAILABLE"))
                .andExpect(city("paris", "total.reason", "SOURCE_UNAVAILABLE"))
                .andExpect(city("paris", "directFare", null))
                .andExpect(city("dubai", "fare.reason", "NO_FARE"))
                .andExpect(city("tokyo", "visa.value.status", "unconfirmed"))
                .andExpect(city("tokyo", "fare.value.price.amount", 900))
                .andExpect(jsonPath("$.popularitySource").value(nullValue()));
    }

    @Test
    void leavesTheVisaOpenWithoutACitizenship() throws Exception {
        fare("PAR", "2027-03-10", "2027-03-13", 300);

        anywhere("BAK", null)
                .andExpect(city("paris", "visa.reason", "CITIZENSHIP_REQUIRED"))
                .andExpect(city("paris", "visaCostIncluded", false))
                .andExpect(city("paris", "total.value.min", 300 + 150 + 80 + 20));
    }

    @Test
    void marksPopularCities() throws Exception {
        popular("IST", "MOW");
        anywhere("BAK", "AZ")
                .andExpect(city("istanbul", "isPopular", true))
                .andExpect(city("paris", "isPopular", false))
                .andExpect(jsonPath("$.popularitySource.checkedAt").value("2027-01-01"));

        popular("MOW");   // not one of our cities, so the filter would be empty
        anywhere("BAK", "AZ")
                .andExpect(city("istanbul", "isPopular", null))
                .andExpect(jsonPath("$.popularitySource").value(nullValue()));
    }

    @Test
    void leavesOutTheOriginAndRejectsInvalidInput() throws Exception {
        anywhere("SAW", "AZ").andExpect(jsonPath("$.items", hasSize(13)));
        anywhere("Baku", "AZ").andExpect(jsonPath("$.fields.origin").value("INVALID_INPUT"));
        anywhere("BAK", "azerbaijan").andExpect(jsonPath("$.fields.citizenship").value("INVALID_INPUT"));
    }

    @Test
    void reportsAnUnknownOrigin() throws Exception {
        when(fares.quote(any(), any())).thenThrow(ApiException.notFound(ErrorCode.ORIGIN_NOT_FOUND, "unknown"));

        anywhere("XQX", "AZ").andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ORIGIN_NOT_FOUND"));
    }

    private void popular(String... cities) {
        when(popular.from("BAK")).thenReturn(Optional.of(
                new PopularDirections.Popular(Set.of(cities), LocalDate.parse("2027-01-01"))));
    }

    private ResultActions anywhere(String origin, String citizenship) throws Exception {
        var request = get("/v1/anywhere").param("origin", origin).param("locale", "az")
                .param("departOn", "2027-03-10").param("returnOn", "2027-03-13");
        return mvc.perform(citizenship == null ? request : request.param("citizenship", citizenship));
    }

    private static ResultMatcher city(String id, String field, Object value) {
        return jsonPath("$.items[?(@.destinationId == '" + id + "')]." + field).value(Matchers.contains(value));
    }

    private void fare(String iata, String departOn, String returnOn, long price) {
        TripDates trip = new TripDates(LocalDate.parse(departOn), LocalDate.parse(returnOn));
        Fare fare = new Fare(trip.departOn(), trip.returnOn(), price, 1, 0, LocalDate.parse("2026-12-31"));
        when(fares.quote(new Route("BAK", iata), trip)).thenReturn(new FareQuote(Maybe.of(fare), null));
    }
}
