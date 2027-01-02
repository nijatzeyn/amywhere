package com.amywhere.budget;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.amywhere.PostgresTestConfiguration;
import com.amywhere.common.TripDates;
import com.amywhere.exchangerate.ExchangeRate;
import com.amywhere.exchangerate.ExchangeRateRepository;
import com.amywhere.flight.Fare;
import com.amywhere.flight.FareService;
import com.amywhere.flight.FareSourceException;
import com.amywhere.flight.Route;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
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

/** Today is 1 January 2027, so 1 April is the last departure. Costs are those of content-fixture. */
@SpringBootTest(properties = "amywhere.content-location=classpath:/content-fixture/")
@AutoConfigureMockMvc
@Import(PostgresTestConfiguration.class)
class TripIdeasApiTest {

    @TestConfiguration(proxyBeanMethods = false)
    static class FixedClock {

        @Bean
        @Primary
        Clock fixedClock() {
            return Clock.fixed(Instant.parse("2027-01-01T10:00:00Z"), ZoneId.of("Asia/Baku"));
        }
    }

    private record Stored(Route route, Fare fare) {
    }

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ExchangeRateRepository rates;

    @MockitoBean
    private FareService fares;

    private final List<Stored> stored = new ArrayList<>();
    private final List<Stored> gone = new ArrayList<>();

    /** Behaves like the real one: a fare that cannot be confirmed is removed. */
    @BeforeEach
    void setUp() {
        rates.deleteAll();
        rates.save(new ExchangeRate("EUR", LocalDate.parse("2027-01-01"), new BigDecimal("2")));
        when(fares.mainOrigins()).thenReturn(List.of("BAK", "IST"));
        when(fares.findCandidates(any(), any(), any(), anyInt())).thenAnswer(call -> stored.stream()
                .filter(s -> s.route().equals(call.getArgument(0)))
                .map(Stored::fare)
                .filter(f -> !f.departOn().isBefore(call.getArgument(1)) && !f.departOn().isAfter(call.getArgument(2)))
                .filter(f -> f.departOn().plusDays(call.<Integer>getArgument(3)).equals(f.returnOn()))
                .sorted(Comparator.comparingLong(Fare::priceAzn))
                .toList());
        when(fares.findConfirmed(any(), any())).thenAnswer(call -> {
            TripDates trip = call.getArgument(1);
            stored.removeAll(gone);
            return stored.stream().filter(s -> s.route().equals(call.getArgument(0))
                            && s.fare().departOn().equals(trip.departOn()) && s.fare().returnOn().equals(trip.returnOn()))
                    .map(Stored::fare).findFirst();
        });
    }

    /** Tbilisi high end: fare + 14 insurance + nights x 50 + days x 25. Istanbul: nights x 60 + days x 35. */
    @Test
    void picksTheCheapestTotalOfEachCityWithinTheWindow() throws Exception {
        store("TBS", "2027-02-10", 4, 300);    // 564
        store("TBS", "2027-02-11", 7, 290);    // the cheaper fare, but 779
        store("TBS", "2027-02-12", 3, 1);      // too short
        store("TBS", "2027-02-12", 8, 1);      // too long
        store("TBS", "2027-04-02", 4, 1);      // day 91
        store("IST", "2027-04-01", 4, 100);    // day 90, 420

        ideas("BAK", "AZ").andExpect(status().isOk())
                .andExpect(jsonPath("$.originSupported").value(true))
                .andExpect(jsonPath("$.ideas[*].destinationId").value(contains("istanbul", "tbilisi")))
                .andExpect(jsonPath("$.ideas[0].total.max").value(420))
                .andExpect(jsonPath("$.ideas[0].days").value(4))
                .andExpect(jsonPath("$.ideas[0].departOn").value("2027-04-01"))
                .andExpect(jsonPath("$.ideas[0].visa.requirement").value("none"))
                .andExpect(jsonPath("$.ideas[0].visaCostIncluded").value(true))
                .andExpect(jsonPath("$.ideas[0].insuranceCostIncluded").value(nullValue()))
                .andExpect(jsonPath("$.ideas[1].total.max").value(564))
                .andExpect(jsonPath("$.ideas[1].fare.price.amount").value(300));
    }

    @Test
    void triesTheNextFareWhenTheCheapestIsGone() throws Exception {
        gone.add(store("IST", "2027-02-10", 4, 100));
        store("IST", "2027-02-20", 4, 130);

        ideas("BAK", "AZ").andExpect(jsonPath("$.ideas[*].fare.price.amount").value(contains(130)));
    }

    @Test
    void usesStoredFaresWhenTheSourceIsDown() throws Exception {
        store("IST", "2027-02-10", 4, 100);
        when(fares.findConfirmed(any(), any())).thenThrow(new FareSourceException("down", null));

        ideas("BAK", "AZ").andExpect(jsonPath("$.ideas[*].fare.price.amount").value(contains(100)));
    }

    /** Schengen needs 15 days. The Japanese rule is unconfirmed, and Cairo has no exchange rate. */
    @Test
    void leavesOutCitiesWithVisaProblemsOrWithoutATotal() throws Exception {
        store("PAR", "2027-01-10", 4, 100);
        store("TYO", "2027-03-10", 4, 100);
        store("CAI", "2027-03-10", 4, 100);

        ideas("BAK", "AZ").andExpect(jsonPath("$.ideas", hasSize(0)));
    }

    @Test
    void leavesTheVisaOpenWithoutACitizenship() throws Exception {
        store("PAR", "2027-01-10", 4, 100);

        ideas("BAK", null)
                .andExpect(jsonPath("$.ideas[*].destinationId").value(contains("paris")))
                .andExpect(jsonPath("$.ideas[0].visa").value(nullValue()))
                .andExpect(jsonPath("$.ideas[0].visaCostIncluded").value(false));
    }

    @Test
    void returnsAtMostFourIdeasAndNeverTheOriginItself() throws Exception {
        for (String city : List.of("TBS", "PAR", "BRU", "TYO", "DXB", "IST")) {
            stored.add(new Stored(new Route("IST", city), fare("2027-03-10", 4, 100)));
        }
        ideas("ist", null).andExpect(jsonPath("$.ideas", hasSize(4)))
                .andExpect(jsonPath("$.ideas[?(@.destinationId == 'istanbul')]").isEmpty());
    }

    @Test
    void saysThatOtherOriginsAreNotSupported() throws Exception {
        ideas("LON", "AZ").andExpect(jsonPath("$.originSupported").value(false))
                .andExpect(jsonPath("$.ideas", hasSize(0)));
        ideas("London", "AZ").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.origin").value("INVALID_INPUT"));
    }

    private ResultActions ideas(String origin, String citizenship) throws Exception {
        var request = get("/v1/trip-ideas").param("origin", origin).param("locale", "az");
        return mvc.perform(citizenship == null ? request : request.param("citizenship", citizenship));
    }

    private Stored store(String iata, String departOn, int days, long price) {
        Stored fare = new Stored(new Route("BAK", iata), fare(departOn, days, price));
        stored.add(fare);
        return fare;
    }

    private static Fare fare(String departOn, int days, long price) {
        LocalDate day = LocalDate.parse(departOn);
        return new Fare(day, day.plusDays(days - 1), price, 0, 0, LocalDate.parse("2026-12-31"));
    }
}
