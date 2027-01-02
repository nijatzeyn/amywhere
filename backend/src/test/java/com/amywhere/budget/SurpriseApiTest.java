package com.amywhere.budget;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.amywhere.PostgresTestConfiguration;
import com.amywhere.common.Maybe;
import com.amywhere.common.Missing;
import com.amywhere.common.TripDates;
import com.amywhere.exchangerate.ExchangeRate;
import com.amywhere.exchangerate.ExchangeRateRepository;
import com.amywhere.flight.Fare;
import com.amywhere.flight.FareQuote;
import com.amywhere.flight.FareService;
import com.amywhere.flight.Route;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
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
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** Today is 1 January 2027. Costs are those of content-fixture. */
@SpringBootTest(properties = "amywhere.content-location=classpath:/content-fixture/")
@AutoConfigureMockMvc
@Import(PostgresTestConfiguration.class)
class SurpriseApiTest {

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

    @BeforeEach
    void setUp() {
        rates.deleteAll();
        rates.save(new ExchangeRate("EUR", LocalDate.parse("2027-01-01"), new BigDecimal("2")));
        when(fares.quote(any(), any())).thenReturn(new FareQuote(Maybe.missing(Missing.NO_FARE), null));
    }

    /**
     * Tickets cost 300, four days from 10 March. Paris 781|1211 with a visa, Tbilisi 430|564, Istanbul
     * 450|620, Brussels from about 513 with a visa. The Japanese rule is unconfirmed, Cairo has no total.
     */
    @Test
    void putsEnoughFirstAndThenPossibleWithSavings() throws Exception {
        marchFares();

        surprise(600, 4, "2027-03-10")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.results[*].destinationId").value(contains("tbilisi", "istanbul", "brussels")))
                .andExpect(jsonPath("$.results[*].verdict")
                        .value(contains("enough", "possible_with_savings", "possible_with_savings")))
                .andExpect(jsonPath("$.results[0].total.max").value(564))
                .andExpect(jsonPath("$.results[0].fare.price.amount").value(300))
                .andExpect(jsonPath("$.results[0].visa.requirement").value("none"))
                .andExpect(jsonPath("$.results[0].reason.kind").value("price"))
                .andExpect(jsonPath("$.results[0].reason.text").value(nullValue()))
                .andExpect(jsonPath("$.results[*].localFeesIncluded").value(contains(false, false, true)))
                .andExpect(jsonPath("$.suggestionsType").value(nullValue()))
                .andExpect(jsonPath("$.pricesMissing").value(false));
    }

    @Test
    void offersTheNearestTripsWhenNothingFits() throws Exception {
        marchFares();

        surprise(435 - 6, 4, "2027-03-10")   // 564 is more than 30% over it
                .andExpect(jsonPath("$.suggestionsType").value("cheapestOverBudget"))
                .andExpect(jsonPath("$.results", hasSize(3)))
                .andExpect(jsonPath("$.results[0].destinationId").value("tbilisi"))
                .andExpect(jsonPath("$.results[0].verdict").value("not_enough"));
    }

    /** The example of US-9: ten days are too few for a Schengen visa. */
    @Test
    void leavesOutCitiesWithoutTimeForTheVisa() throws Exception {
        fare("PAR", "2027-01-11", "2027-01-14", 100);
        fare("IST", "2027-01-11", "2027-01-14", 100);

        surprise(5000, 4, "2027-01-11")
                .andExpect(jsonPath("$.results[*].destinationId").value(contains("istanbul")));
    }

    @Test
    void namesAConfirmedEventDuringTheTrip() throws Exception {
        fare("IST", "2027-01-24", "2027-01-27", 100);

        surprise(5000, 4, "2027-01-24")
                .andExpect(jsonPath("$.results[0].reason.kind").value("event"))
                .andExpect(jsonPath("$.results[0].reason.text").value("Festival ru"));
        fare("IST", "2027-02-11", "2027-02-14", 100);
        surprise(5000, 4, "2027-02-11")
                .andExpect(jsonPath("$.results[0].reason.kind").value("price"));
    }

    @Test
    void saysThatPricesAreMissingWhenTheSourceIsDown() throws Exception {
        when(fares.quote(any(), any())).thenReturn(new FareQuote(Maybe.missing(Missing.SOURCE_UNAVAILABLE), null));

        surprise(5000, 4, "2027-03-10")
                .andExpect(jsonPath("$.results", hasSize(0)))
                .andExpect(jsonPath("$.pricesMissing").value(true));
    }

    @ParameterizedTest
    @CsvSource(delimiter = ';', value = {
        "'\"AZ\"'; 'null'; citizenship; CITIZENSHIP_REQUIRED",
        "'\"AZ\"'; '\"GE\"'; citizenship; CITIZENSHIP_UNSUPPORTED",
        "'\"days\":4'; '\"days\":0'; days; INVALID_INPUT",
        "'\"days\":4'; '\"days\":31'; days; TRIP_TOO_LONG",
        "'\"days\":4'; '\"days\":null'; days; INVALID_INPUT",
        "'600'; '0'; budget; BUDGET_NOT_POSITIVE",
        "2027-03-10; 2026-12-31; departOn; DATE_IN_PAST",
        "'\"BAK\"'; '\"Baku\"'; origin; INVALID_INPUT"
    })
    void rejectsInvalidInput(String valid, String invalid, String field, String code) throws Exception {
        send(body(600, 4, "2027-03-10").replace(valid, invalid))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields." + field).value(code));
    }

    private void marchFares() {
        for (String city : new String[] {"PAR", "TBS", "IST", "BRU", "TYO", "CAI"}) {
            fare(city, "2027-03-10", "2027-03-13", 300);
        }
    }

    private ResultActions surprise(long budget, int days, String departOn) throws Exception {
        return send(body(budget, days, departOn));
    }

    private ResultActions send(String body) throws Exception {
        return mvc.perform(post("/v1/surprise").contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private static String body(long budget, int days, String departOn) {
        return """
                {"origin":"BAK","budget":{"amount":%d,"currency":"AZN"},"days":%d,"departOn":"%s",\
                "citizenship":"AZ","locale":"ru"}""".formatted(budget, days, departOn);
    }

    private void fare(String iata, String departOn, String returnOn, long price) {
        TripDates trip = new TripDates(LocalDate.parse(departOn), LocalDate.parse(returnOn));
        Fare fare = new Fare(trip.departOn(), trip.returnOn(), price, 1, 0, LocalDate.parse("2026-12-31"));
        when(fares.quote(new Route("BAK", iata), trip)).thenReturn(new FareQuote(Maybe.of(fare), null));
    }
}
