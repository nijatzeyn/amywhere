package com.amywhere.place;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.amywhere.PostgresTestConfiguration;
import com.amywhere.exchangerate.ExchangeRate;
import com.amywhere.exchangerate.ExchangeRateRepository;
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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@SpringBootTest(properties = "amywhere.content-location=classpath:/content-fixture/")
@AutoConfigureMockMvc
@Import(PostgresTestConfiguration.class)
class ContentApiTest {

    /** 21:00 UTC on 31 December is already 1 January in Baku. */
    @TestConfiguration(proxyBeanMethods = false)
    static class FixedClock {

        @Bean
        @Primary
        Clock fixedClock() {
            return Clock.fixed(Instant.parse("2026-12-31T21:00:00Z"), ZoneId.of("Asia/Baku"));
        }
    }

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ExchangeRateRepository rates;

    @Autowired
    private PlaceLoader loader;

    @BeforeEach
    void setRates() {
        rates.deleteAll();
        rate("2026-12-30", "1.5");
        rate("2026-12-31", "2");
    }

    @Test
    void returnsPlacesInFileOrderWithPricesInManats() throws Exception {
        content("2027-01-05", "2027-01-09", "ru")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.places[*].id")
                        .value(contains("par-tower", "par-museum", "par-garden", "par-alley")))
                .andExpect(jsonPath("$.places[0].kind").value("famous"))
                .andExpect(jsonPath("$.places[0].name").value("Tower ru"))
                .andExpect(jsonPath("$.places[0].cost.min").value(73))
                .andExpect(jsonPath("$.places[0].cost.max").value(73))
                .andExpect(jsonPath("$.places[0].cost.currency").value("AZN"))
                .andExpect(jsonPath("$.places[0].localCost.min").value(36.7))
                .andExpect(jsonPath("$.places[0].localCost.currency").value("EUR"))
                .andExpect(jsonPath("$.places[0].mapUrl")
                        .value("https://www.google.com/maps/search/?api=1&query=Test+Tower+%26+Caf%C3%A9"))
                .andExpect(jsonPath("$.places[0].sourceUrl").value("https://example.com/tower-old"))
                .andExpect(jsonPath("$.places[0].checkedAt").value("2026-12-30"))
                .andExpect(jsonPath("$.places[0].status").value("unconfirmed"))
                .andExpect(jsonPath("$.places[0].contentLocale").value("ru"))
                .andExpect(jsonPath("$.places[0].isStale").value(false))
                .andExpect(jsonPath("$.places[0].note").value(nullValue()))
                .andExpect(jsonPath("$.places[1].note").value("Book ahead (ru)"))
                .andExpect(jsonPath("$.places[1].checkBeforeVisit").value(true));
    }

    /** The example of US-3: the carnival is two weeks after the trip. Today is 1 January. */
    @Test
    void separatesEventsDuringTheTripFromThoseNearIt() throws Exception {
        content("venice", "2027-01-05", "2027-01-09", "ru")
                .andExpect(jsonPath("$.events[*].id").value(contains("vce-concert", "vce-new-year", "vce-carnival")))
                .andExpect(jsonPath("$.events[*].shiftDays").value(contains(0, -4, 14)))
                .andExpect(jsonPath("$.events[*].placement")
                        .value(contains("duringTrip", "ifYouShift", "ifYouShift")))
                .andExpect(jsonPath("$.events[*].dateConfirmed").value(contains(false, true, true)))
                .andExpect(jsonPath("$.events[0].name").value("Concert ru"))
                .andExpect(jsonPath("$.events[0].isStale").value(true))
                .andExpect(jsonPath("$.events[0].sourceUrl").value("https://example.com/concert"))
                .andExpect(jsonPath("$.events[0].source").doesNotExist());
    }

    @Test
    void showsTheRisksOfEveryMonthOfTheTrip() throws Exception {
        content("venice", "2027-01-05", "2027-01-09", "en")
                .andExpect(jsonPath("$.risks[*].id").value(contains("vce-high-water")))
                .andExpect(jsonPath("$.risks[0].kind").value("flood"))
                .andExpect(jsonPath("$.risks[0].impact").value("Impact en"))
                .andExpect(jsonPath("$.risks[0].advice").value("Advice en"));
        content("venice", "2027-01-30", "2027-02-02", "en")
                .andExpect(jsonPath("$.risks[*].id").value(contains("vce-high-water", "vce-crowds", "vce-museum")))
                .andExpect(jsonPath("$.risks[0].months").value(contains(1)))
                .andExpect(jsonPath("$.risks[2].months").value(contains(1, 2)))
                .andExpect(jsonPath("$.risks[2].startsOn").value("2027-01-31"));
        content("dubai", "2027-01-05", "2027-01-09", "en").andExpect(jsonPath("$.risks").isEmpty());
        content("dubai", "2027-06-05", "2027-06-09", "en")
                .andExpect(jsonPath("$.risks[*].id").value(contains("dxb-museum")))
                .andExpect(jsonPath("$.risks[0].endsOn").value(nullValue()));
    }

    @Test
    void showsOnlyLocalFeesValidDuringTheTrip() throws Exception {
        content("venice", "2027-02-05", "2027-02-09", "en")
                .andExpect(jsonPath("$.localFees[*].id").value(contains("vce-tax", "vce-entry")))
                .andExpect(jsonPath("$.localFees[*].includedInTotal").value(contains(true, false)))
                .andExpect(jsonPath("$.localFees[*].obligation").value(contains("mandatory", "optional")))
                .andExpect(jsonPath("$.localFees[0].basis.unit").value("personNight"))
                .andExpect(jsonPath("$.localFees[0].basis.rate").value(4.5))
                .andExpect(jsonPath("$.localFees[0].amount.min").value(36))
                .andExpect(jsonPath("$.localFees[0].basis.maxNights").value(5))
                .andExpect(jsonPath("$.localFees[0].appliesTo").value("Everyone en"));
        content("venice", "2027-01-05", "2027-01-09", "en")
                .andExpect(jsonPath("$.localFees[0].amount").value(nullValue()))
                .andExpect(jsonPath("$.localFees[0].includedInTotal").value(false));
    }

    @Test
    void tellsNotCollectedFromNone() throws Exception {
        content("rome", "2027-01-05", "2027-01-09", "en")
                .andExpect(jsonPath("$.events").value(nullValue()))
                .andExpect(jsonPath("$.risks").value(nullValue()))
                .andExpect(jsonPath("$.localFees").value(nullValue()));
        content("venice", "2027-06-05", "2027-06-09", "en")
                .andExpect(jsonPath("$.events").isEmpty())
                .andExpect(jsonPath("$.events").isArray());
    }

    @Test
    void separatesFreeFromUnknownAndMarksOldData() throws Exception {
        content("2027-01-05", "2027-01-09", "en")
                .andExpect(jsonPath("$.places[2].kind").value("hiddenGem"))
                .andExpect(jsonPath("$.places[2].cost.max").value(0))
                .andExpect(jsonPath("$.places[2].isStale").value(true))
                .andExpect(jsonPath("$.places[3].cost").value(nullValue()))
                .andExpect(jsonPath("$.places[3].localCost").value(nullValue()))
                .andExpect(jsonPath("$.places[3].sourceUrl").value("https://example.com/alley"));
    }

    @Test
    void hidesThePriceWhenItIsUnknownForPartOfTheTrip() throws Exception {
        content("2027-01-09", "2027-01-11", "en").andExpect(jsonPath("$.places[0].localCost").value(nullValue()));
        // The museum has no price after 30 September.
        content("2027-09-29", "2027-10-02", "en").andExpect(jsonPath("$.places[1].localCost").value(nullValue()));
    }

    @Test
    void joinsPricesWhenTheTripCrossesASeasonAndShowsTheLeastCertainSource() throws Exception {
        content("2027-03-30", "2027-04-02", "en")
                .andExpect(jsonPath("$.places[1].cost.min").value(20))
                .andExpect(jsonPath("$.places[1].cost.max").value(44))
                .andExpect(jsonPath("$.places[1].status").value("conflicting"))
                .andExpect(jsonPath("$.places[1].sourceUrl").value("https://example.com/museum-summer"));
    }

    @ParameterizedTest
    @CsvSource({"2026-12-25,true", "2026-12-24,false"})
    void usesARateForSevenDaysAtMost(String rateDate, boolean shown) throws Exception {
        rates.deleteAll();
        rate(rateDate, "2");

        content("2027-01-05", "2027-01-09", "en")
                .andExpect(shown
                        ? jsonPath("$.places[0].cost.min").value(73)
                        : jsonPath("$.places[0].cost").value(nullValue()))
                .andExpect(jsonPath("$.places[0].localCost.max").value(36.7))
                .andExpect(jsonPath("$.places[2].cost.min").value(0));
    }

    @Test
    void returnsAnEmptyListForACityWithoutPlaces() throws Exception {
        mvc.perform(get("/v1/destinations/berlin/content?departOn=2027-01-05&returnOn=2027-01-09&locale=az"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.places").isEmpty());
    }

    @ParameterizedTest
    @CsvSource({
        "nowhere,2027-01-05,2027-01-09,404,DESTINATION_NOT_FOUND",
        "paris,2026-12-31,2027-01-09,400,DATE_IN_PAST",
        "paris,2027-01-05,2027-01-04,400,RETURN_BEFORE_DEPARTURE",
        "paris,2027-01-05,2027-02-04,400,TRIP_TOO_LONG",
        "paris,05.01.2027,2027-01-09,400,INVALID_INPUT"
    })
    void rejectsInvalidRequests(String id, String departOn, String returnOn, int status, String code)
            throws Exception {
        mvc.perform(get("/v1/destinations/{id}/content", id)
                        .param("departOn", departOn).param("returnOn", returnOn).param("locale", "az"))
                .andExpect(status().is(status))
                .andExpect(jsonPath("$.code").value(code));
    }

    @Test
    void canLoadTheSameFilesAgain() throws Exception {
        loader.run(null);
        content("2027-01-05", "2027-01-09", "az").andExpect(jsonPath("$.places.length()").value(4));
    }

    @Test
    void describesTheStaleFlagUnderItsContractName() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(jsonPath("$.components.schemas.PlaceResponse.properties.isStale").exists())
                .andExpect(jsonPath("$.components.schemas.PlaceResponse.properties.stale").doesNotExist());
    }

    private ResultActions content(String departOn, String returnOn, String locale) throws Exception {
        return content("paris", departOn, returnOn, locale);
    }

    private ResultActions content(String id, String departOn, String returnOn, String locale) throws Exception {
        return mvc.perform(get("/v1/destinations/{id}/content", id)
                .param("departOn", departOn).param("returnOn", returnOn).param("locale", locale));
    }

    private void rate(String date, String aznPerUnit) {
        rates.save(new ExchangeRate("EUR", LocalDate.parse(date), new BigDecimal(aznPerUnit)));
    }
}
