package com.amywhere.budget;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.amywhere.PostgresTestConfiguration;
import com.amywhere.common.TripDates;
import com.amywhere.exchangerate.ExchangeRate;
import com.amywhere.exchangerate.ExchangeRateRepository;
import com.amywhere.flight.AlternativeDatesFinder;
import com.amywhere.flight.Fare;
import com.amywhere.flight.FareService;
import com.amywhere.flight.FareSourceException;
import com.amywhere.flight.Route;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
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

/** Today is 1 January 2027 and 1 EUR is 2 AZN. The costs are the invented ones in content-fixture. */
@SpringBootTest(properties = "amywhere.content-location=classpath:/content-fixture/")
@AutoConfigureMockMvc
@Import(PostgresTestConfiguration.class)
class BudgetApiTest {

    private static final TripDates FOUR_DAYS = new TripDates(date("2027-03-10"), date("2027-03-13"));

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
    private AlternativeDatesFinder otherDates;

    @BeforeEach
    void setUp() {
        rates.deleteAll();
        rates.save(new ExchangeRate("EUR", LocalDate.parse("2027-01-01"), new BigDecimal("2")));
        rates.save(new ExchangeRate("USD", LocalDate.parse("2027-01-01"), new BigDecimal("1.7")));
        when(fares.findConfirmed(any(), any())).thenReturn(Optional.empty());
        when(otherDates.find(any(), any(), any())).thenReturn(List.of());
    }

    /** Lodging 3 x (50|200), food 4 x (20|40), transport 4 x 5, visa 70 + 61. */
    @Test
    void addsUpEveryComponent() throws Exception {
        fare("PAR", FOUR_DAYS, 300);

        estimate("paris", null, "AZ")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.components[*].kind").value(contains(
                        "ticket", "visa", "insurance", "lodging", "food", "transport", "localFees")))
                .andExpect(jsonPath("$.components[1].range.value.min").value(131))
                .andExpect(jsonPath("$.components[2].range.reason").value("NO_DATA"))
                .andExpect(jsonPath("$.components[3].range.value.min").value(150))
                .andExpect(jsonPath("$.components[3].range.value.max").value(600))
                .andExpect(jsonPath("$.components[3].sourcesDiffer").value(true))   // 20 and 30: 33%
                .andExpect(jsonPath("$.components[3].sources[0].status").value("unconfirmed"))
                .andExpect(jsonPath("$.components[4].sourcesDiffer").value(false))
                .andExpect(jsonPath("$.components[6].range.reason").value("NO_DATA"))
                .andExpect(jsonPath("$.total.value.min").value(300 + 131 + 150 + 80 + 20))
                .andExpect(jsonPath("$.total.value.max").value(300 + 131 + 600 + 160 + 20))
                .andExpect(jsonPath("$.ticketIncluded").value(true))
                .andExpect(jsonPath("$.visaCostIncluded").value(true))
                .andExpect(jsonPath("$.insuranceCostIncluded").value(false))
                .andExpect(jsonPath("$.verdict").value(nullValue()))
                .andExpect(jsonPath("$.savings").isEmpty())
                .andExpect(jsonPath("$.suggestions").isEmpty());
    }

    /** Tbilisi: 311 + insurance 10|14 + 60|150 + 40|80 + 20 = 441|575. */
    @ParameterizedTest
    @CsvSource({
        "575,enough,,,",
        "574,possible_with_savings,,0,1",
        "441,possible_with_savings,,0,134",
        "440,not_enough,,1,135",
        "300,not_enough,11,141,275"
    })
    void judgesTheWholeTrip(long budget, String verdict, Integer ticketGap, Integer gapMin, Integer gapMax)
            throws Exception {
        fare("TBS", FOUR_DAYS, 311);

        estimate("tbilisi", budget, "AZ")
                .andExpect(jsonPath("$.total.value.min").value(441))
                .andExpect(jsonPath("$.total.value.max").value(575))
                .andExpect(jsonPath("$.insuranceCostIncluded").value(true))
                .andExpect(jsonPath("$.verdict").value(verdict))
                .andExpect(ticketGap == null
                        ? jsonPath("$.ticketShortfall").value(nullValue())
                        : jsonPath("$.ticketShortfall.amount").value(ticketGap))
                .andExpect(gapMin == null
                        ? jsonPath("$.tripShortfall").value(nullValue())
                        : jsonPath("$.tripShortfall.min").value(gapMin))
                .andExpect(gapMax == null
                        ? jsonPath("$.tripShortfall").value(nullValue())
                        : jsonPath("$.tripShortfall.max").value(gapMax));
    }

    @Test
    void comparesOnlyTheTicketInTicketOnlyMode() throws Exception {
        fare("TBS", FOUR_DAYS, 311);
        fare("CAI", FOUR_DAYS, 250);   // has no total, but that does not matter here
        when(otherDates.find(eq(new Route("BAK", "TBS")), eq(FOUR_DAYS), any()))
                .thenReturn(List.of(fareOn("2027-03-12", "2027-03-15", 280)));

        send("tbilisi", "300", "AZ", "ticketOnly")
                .andExpect(jsonPath("$.verdict").value("not_enough"))
                .andExpect(jsonPath("$.ticketShortfall.amount").value(11))
                .andExpect(jsonPath("$.tripShortfall").value(nullValue()))
                .andExpect(jsonPath("$.savings", hasSize(1)))
                .andExpect(jsonPath("$.savings[0].changes[0].kind").value("otherDates"))
                .andExpect(jsonPath("$.savings[0].saved.amount").value(31))
                .andExpect(jsonPath("$.suggestions[*].destinationId").value(contains("cairo")))
                .andExpect(jsonPath("$.suggestions[0].total.max").value(250))
                .andExpect(jsonPath("$.suggestions[0].visaCostIncluded").value(false));
    }

    @Test
    void offersSingleSavingsWhenOneIsEnough() throws Exception {
        fare("TBS", FOUR_DAYS, 311);
        when(otherDates.find(eq(new Route("BAK", "TBS")), eq(FOUR_DAYS), any()))
                .thenReturn(List.of(fareOn("2027-03-12", "2027-03-15", 280)));
        fare("TBS", new TripDates(date("2027-03-10"), date("2027-03-12")), 300);

        // 490 is possible with savings: cheap stay gives 485, dates 544, two nights 499
        estimate("tbilisi", 490L, "AZ")
                .andExpect(jsonPath("$.verdict").value("possible_with_savings"))
                .andExpect(jsonPath("$.savings[*].changes[0].kind")
                        .value(contains("cheaperStay", "fewerNights", "otherDates")))
                .andExpect(jsonPath("$.savings[0].total.max").value(485))
                .andExpect(jsonPath("$.savings[0].saved.amount").value(90))
                .andExpect(jsonPath("$.savings[0].changes[0].lodging.max").value(60))
                .andExpect(jsonPath("$.savings[1].changes[0].nights").value(2))
                .andExpect(jsonPath("$.savings[2].changes[0].departOn").value("2027-03-12"))
                .andExpect(jsonPath("$.savings[2].changes[0].nights").doesNotExist());
    }

    @Test
    void combinesTwoSavingsWhenOneIsNotEnough() throws Exception {
        fare("TBS", FOUR_DAYS, 311);
        when(otherDates.find(eq(new Route("BAK", "TBS")), eq(FOUR_DAYS), any()))
                .thenReturn(List.of(fareOn("2027-03-12", "2027-03-15", 280)));

        // stay alone: 485, dates alone: 544, both: 454
        estimate("tbilisi", 460L, "AZ")
                .andExpect(jsonPath("$.savings[0].changes[*].kind").value(contains("otherDates", "cheaperStay")))
                .andExpect(jsonPath("$.savings[0].total.max").value(454))
                .andExpect(jsonPath("$.savings[0].saved.amount").value(121));
    }

    /** Two nights: 395|489. With a hostel as well: 395|429, which fits. */
    @Test
    void addsATwoStepSavingThatFitsAfterTheSingleOnes() throws Exception {
        fare("TBS", FOUR_DAYS, 311);
        fare("TBS", new TripDates(date("2027-03-10"), date("2027-03-12")), 300);

        estimate("tbilisi", 440L, "AZ")
                .andExpect(jsonPath("$.savings[0].changes[*].kind").value(contains("fewerNights")))
                .andExpect(jsonPath("$.savings[0].total.max").value(489))
                .andExpect(jsonPath("$.savings[1].changes[*].kind").value(contains("fewerNights", "cheaperStay")))
                .andExpect(jsonPath("$.savings[1].total.max").value(429));
    }

    /** With a hostel, two nights cost up to 429 and one night up to 334. */
    @Test
    void cutsMoreNightsIfOnlyThatFitsWithACheaperStay() throws Exception {
        fare("TBS", FOUR_DAYS, 311);
        fare("TBS", new TripDates(date("2027-03-10"), date("2027-03-12")), 300);
        fare("TBS", new TripDates(date("2027-03-10"), date("2027-03-11")), 250);

        estimate("tbilisi", 400L, "AZ")
                .andExpect(jsonPath("$.savings[0].changes[0].nights").value(2))
                .andExpect(jsonPath("$.savings[1].changes[0].nights").value(1))
                .andExpect(jsonPath("$.savings[1].changes[1].kind").value("cheaperStay"))
                .andExpect(jsonPath("$.savings[1].total.max").value(334));
    }

    @Test
    void suggestsOtherDestinationsWhenThereIsNoTicketPrice() throws Exception {
        fare("IST", FOUR_DAYS, 200);

        estimate("tbilisi", 600L, "AZ")
                .andExpect(jsonPath("$.verdict").value(nullValue()))
                .andExpect(jsonPath("$.tripShortfall").value(nullValue()))
                .andExpect(jsonPath("$.savings").isEmpty())
                .andExpect(jsonPath("$.suggestionsType").value("withinReach"))
                .andExpect(jsonPath("$.suggestions[*].destinationId").value(contains("istanbul")));
        estimate("tbilisi", 600L, null).andExpect(jsonPath("$.suggestions").isEmpty());
        estimate("tbilisi", null, "AZ").andExpect(jsonPath("$.suggestions").isEmpty());
    }

    /** Budget 400, limit 520. Istanbul: 90|180 + 40|120 + 20 + fare. */
    @Test
    void suggestsOnlySafeDestinationsNearTheBudget() throws Exception {
        fare("TBS", FOUR_DAYS, 900);
        fare("IST", FOUR_DAYS, 200);    // 350|520, exactly at the limit
        fare("DXB", FOUR_DAYS, 10);     // far too expensive there
        fare("TYO", FOUR_DAYS, 10);     // visa rule is not confirmed
        fare("CAI", FOUR_DAYS, 10);     // no exchange rate, so no total
        fare("BER", FOUR_DAYS, 10);     // no visa rule

        estimate("tbilisi", 400L, "AZ")
                .andExpect(jsonPath("$.suggestionsType").value("withinReach"))
                .andExpect(jsonPath("$.suggestions[*].destinationId").value(contains("istanbul")))
                .andExpect(jsonPath("$.suggestions[0].verdict").value("possible_with_savings"))
                .andExpect(jsonPath("$.suggestions[0].shortfall.max").value(120))
                .andExpect(jsonPath("$.suggestions[0].days").value(4))
                .andExpect(jsonPath("$.suggestions[0].fare.price.amount").value(200))
                .andExpect(jsonPath("$.suggestions[0].visa.requirement").value("none"))
                .andExpect(jsonPath("$.suggestions[0].insuranceCostIncluded").value(nullValue()));
    }

    @Test
    void showsTheCheapestTripsWhenNothingIsNear() throws Exception {
        fare("TBS", FOUR_DAYS, 900);
        fare("IST", FOUR_DAYS, 200);
        fare("DXB", FOUR_DAYS, 300);

        estimate("tbilisi", 50L, "AZ")
                .andExpect(jsonPath("$.suggestionsType").value("cheapestOverBudget"))
                .andExpect(jsonPath("$.suggestions[*].destinationId").value(contains("istanbul", "dubai")))
                .andExpect(jsonPath("$.suggestions[0].shortfall.min").value(300));
    }

    @Test
    void leavesOutDestinationsTooLateForAVisa() throws Exception {
        TripDates soon = new TripDates(date("2027-01-10"), date("2027-01-13"));   // Schengen needs 15 days
        fare("TBS", soon, 900);
        fare("PAR", soon, 1);
        fare("IST", soon, 200);

        mvc.perform(post("/v1/budget-estimates").contentType(MediaType.APPLICATION_JSON).content("""
                        {"destinationId":"tbilisi","departOn":"2027-01-10","returnOn":"2027-01-13",
                         "budget":{"amount":700,"currency":"AZN"},"mode":"wholeTrip","citizenship":"AZ"}"""))
                .andExpect(jsonPath("$.suggestions[*].destinationId").value(hasItem("istanbul")))
                .andExpect(jsonPath("$.suggestions[*].destinationId").value(not(hasItem("paris"))));
    }

    /** The fixture knows the Belgian fee of 35 EUR, but not the service fee. */
    @Test
    void includesTheVisaFeeWhenOnlyTheServiceFeeIsUnknown() throws Exception {
        fare("BRU", FOUR_DAYS, 100);

        estimate("brussels", 5000L, "AZ")
                .andExpect(jsonPath("$.components[1].range.value.min").value(70))
                .andExpect(jsonPath("$.visaCostIncluded").value(true))
                .andExpect(jsonPath("$.visaServiceFeeIncluded").value(false))
                .andExpect(jsonPath("$.components[3].range.value.min").value(12))   // 3 nights x (3 + 4 + 4.5) / 3
                .andExpect(jsonPath("$.components[6].range.value.min").value(15))
                .andExpect(jsonPath("$.components[6].sources[0].status").value("unconfirmed"))
                .andExpect(jsonPath("$.total.value.min").value(100 + 70 + 12 + 40 + 20 + 15))
                .andExpect(jsonPath("$.verdict").value("enough"));
    }

    @ParameterizedTest
    @CsvSource({
        "tbilisi,,CITIZENSHIP_REQUIRED,false",     // the visa cost is unknown
        "tbilisi,TR,CITIZENSHIP_UNSUPPORTED,false"
    })
    void givesNoVerdictWithoutAUsableCitizenship(String id, String citizenship, String reason, boolean visaIncluded)
            throws Exception {
        fare("TBS", FOUR_DAYS, 311);

        estimate(id, 5000L, citizenship)
                .andExpect(jsonPath("$.components[1].range.reason").value(reason))
                .andExpect(jsonPath("$.visaCostIncluded").value(visaIncluded))
                .andExpect(jsonPath("$.total.value.min").value(441))
                .andExpect(jsonPath("$.verdict").value(nullValue()));
    }

    @ParameterizedTest
    @CsvSource({"cairo,CAI,SOURCE_UNAVAILABLE", "rome,ROM,NO_DATA"})
    void givesNoTotalWithoutDailyCosts(String id, String iata, String reason) throws Exception {
        fare(iata, FOUR_DAYS, 311);

        estimate(id, 5000L, "AZ")
                .andExpect(jsonPath("$.total.value").value(nullValue()))
                .andExpect(jsonPath("$.total.reason").value(reason))
                .andExpect(jsonPath("$.ticketIncluded").value(true))
                .andExpect(jsonPath("$.verdict").value(nullValue()));
    }

    @Test
    void givesATotalWithoutTheTicketButNoVerdict() throws Exception {
        estimate("tbilisi", 5000L, "AZ")
                .andExpect(jsonPath("$.components[0].range.reason").value("NO_FARE"))
                .andExpect(jsonPath("$.ticketIncluded").value(false))
                .andExpect(jsonPath("$.total.value.min").value(130))
                .andExpect(jsonPath("$.verdict").value(nullValue()));
    }

    @Test
    void usesStoredFaresWhenTheSourceIsDown() throws Exception {
        when(fares.findConfirmed(any(), any())).thenThrow(new FareSourceException("down", null));
        when(fares.findStored(new Route("BAK", "TBS"), FOUR_DAYS))
                .thenReturn(Optional.of(new Fare(FOUR_DAYS.departOn(), FOUR_DAYS.returnOn(), 900, 0, 0, date("2026-12-30"))));
        when(fares.findStored(new Route("BAK", "IST"), FOUR_DAYS))
                .thenReturn(Optional.of(new Fare(FOUR_DAYS.departOn(), FOUR_DAYS.returnOn(), 200, 0, 0, date("2026-12-30"))));

        estimate("tbilisi", 600L, "AZ")
                .andExpect(jsonPath("$.verdict").value("not_enough"))
                .andExpect(jsonPath("$.savings").isEmpty())
                .andExpect(jsonPath("$.suggestions[*].destinationId").value(contains("istanbul")));
    }

    @ParameterizedTest
    @CsvSource(delimiter = ';', value = {
        "{\"amount\":0,\"currency\":\"AZN\"};BUDGET_NOT_POSITIVE",
        "{\"amount\":-5,\"currency\":\"AZN\"};BUDGET_NOT_POSITIVE",
        "{\"amount\":500,\"currency\":\"USD\"};INVALID_INPUT",
        "{\"amount\":300.50,\"currency\":\"AZN\"};INVALID_INPUT",
        "{\"amount\":1e999999999,\"currency\":\"AZN\"};INVALID_INPUT",
        "{\"currency\":\"AZN\"};INVALID_INPUT",
        "{\"amount\":\"abc\",\"currency\":\"AZN\"};INVALID_INPUT",
        "[;INVALID_INPUT"
    })
    void rejectsAnInvalidBudgetWithoutRepeatingIt(String budget, String code) throws Exception {
        send("tbilisi", budget, "AZ", "wholeTrip")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(code))
                .andExpect(result -> org.assertj.core.api.Assertions
                        .assertThat(result.getResponse().getContentAsString()).doesNotContain("abc", "-5"));
    }

    private ResultActions estimate(String id, Long budget, String citizenship) throws Exception {
        return send(id, budget == null ? "null" : budget.toString(), citizenship, "wholeTrip");
    }

    private ResultActions send(String id, String budget, String citizenship, String mode) throws Exception {
        String money = budget.matches("\\d+") ? "{\"amount\":" + budget + ",\"currency\":\"AZN\"}" : budget;
        String country = citizenship == null ? "null" : "\"" + citizenship + "\"";
        return mvc.perform(post("/v1/budget-estimates").contentType(MediaType.APPLICATION_JSON).content("""
                {"destinationId":"%s","departOn":"2027-03-10","returnOn":"2027-03-13",
                 "budget":%s,"mode":"%s","citizenship":%s}""".formatted(id, money, mode, country)));
    }

    private void fare(String iata, TripDates trip, long price) {
        when(fares.findConfirmed(new Route("BAK", iata), trip)).thenReturn(Optional.of(
                new Fare(trip.departOn(), trip.returnOn(), price, 0, 0, date("2027-01-01"))));
    }

    private static Fare fareOn(String departOn, String returnOn, long price) {
        return new Fare(date(departOn), date(returnOn), price, 0, 0, date("2027-01-01"));
    }

    private static LocalDate date(String value) {
        return LocalDate.parse(value);
    }
}
