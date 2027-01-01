package com.amywhere.visa;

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
class VisaApiTest {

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

    @BeforeEach
    void setRate() {
        rates.deleteAll();
        rates.save(new ExchangeRate("EUR", LocalDate.parse("2027-01-01"), new BigDecimal("2")));
    }

    @Test
    void returnsTheWholeRule() throws Exception {
        visa("paris", "AZ", "2027-09-01", "en")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reason").value(nullValue()))
                .andExpect(jsonPath("$.value.requirement").value("visa"))
                .andExpect(jsonPath("$.value.type").value("Schengen C"))
                .andExpect(jsonPath("$.value.applyAt").value("Centre, Baku"))
                .andExpect(jsonPath("$.value.appliesInOtherCountry").value(false))
                .andExpect(jsonPath("$.value.processingDays.max").value(45))
                .andExpect(jsonPath("$.value.fee.amount").value(70))
                .andExpect(jsonPath("$.value.localFee.amount").value(35))
                .andExpect(jsonPath("$.value.localFee.currency").value("EUR"))
                .andExpect(jsonPath("$.value.serviceFee.amount").value(61))
                .andExpect(jsonPath("$.value.applicationOpensAt").value("2027-03-01"))
                .andExpect(jsonPath("$.value.daysLeft").value(243))
                .andExpect(jsonPath("$.value.warningLevel").value("none"))
                .andExpect(jsonPath("$.value.status").value("confirmed"))
                .andExpect(jsonPath("$.value.isStale").value(false))
                .andExpect(jsonPath("$.value.contentLocale").value("en"));
    }

    @Test
    void showsAzerbaijaniTextWhenThereIsNoTranslation() throws Exception {
        visa("paris", "AZ", "2027-01-10", "ru")
                .andExpect(jsonPath("$.value.contentLocale").value("az"))
                .andExpect(jsonPath("$.value.notes").value(contains("Görüş lazımdır", "İki boş səhifə")))
                .andExpect(jsonPath("$.value.warningLevel").value("red"));
    }

    @Test
    void marksOldDataOpenFieldsAndADifferentMission() throws Exception {
        visa("brussels", "AZ", "2027-02-01", "az")
                .andExpect(jsonPath("$.value.applyCountryCode").value("FR"))
                .andExpect(jsonPath("$.value.appliesInOtherCountry").value(true))
                .andExpect(jsonPath("$.value.serviceFee").value(nullValue()))
                .andExpect(jsonPath("$.value.fieldStatuses[0].field").value("serviceFee"))
                .andExpect(jsonPath("$.value.fieldStatuses[0].status").value("missing"))
                .andExpect(jsonPath("$.value.isStale").value(true))
                .andExpect(jsonPath("$.value.warningLevel").value("yellow"));
    }

    @Test
    void handlesAVisaFreeCountry() throws Exception {
        visa("tbilisi", "AZ", "2027-01-01", "az")
                .andExpect(jsonPath("$.value.requirement").value("none"))
                .andExpect(jsonPath("$.value.fee").value(nullValue()))
                .andExpect(jsonPath("$.value.warningLevel").value("none"));
    }

    @Test
    void keepsTheFeeWithoutAnExchangeRate() throws Exception {
        rates.deleteAll();
        visa("paris", "AZ", "2027-09-01", "az")
                .andExpect(jsonPath("$.value.fee").value(nullValue()))
                .andExpect(jsonPath("$.value.localFee.amount").value(35));
    }

    @ParameterizedTest
    @CsvSource({"paris,,CITIZENSHIP_REQUIRED", "paris,TR,CITIZENSHIP_UNSUPPORTED", "berlin,AZ,NO_DATA"})
    void explainsWhyThereIsNoAnswer(String id, String citizenship, String reason) throws Exception {
        visa(id, citizenship, "2027-02-01", "az")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.value").value(nullValue()))
                .andExpect(jsonPath("$.reason").value(reason));
    }

    @ParameterizedTest
    @CsvSource({
        "paris,Azerbaijan,2027-02-01,400,INVALID_INPUT",
        "paris,AZ,2026-12-31,400,DATE_IN_PAST",
        "nowhere,AZ,2027-02-01,404,DESTINATION_NOT_FOUND"
    })
    void rejectsInvalidRequests(String id, String citizenship, String departOn, int status, String code)
            throws Exception {
        visa(id, citizenship, departOn, "az")
                .andExpect(status().is(status))
                .andExpect(jsonPath("$.code").value(code));
    }

    private ResultActions visa(String id, String citizenship, String departOn, String locale) throws Exception {
        var request = get("/v1/destinations/{id}/visa", id).param("departOn", departOn).param("locale", locale);
        return mvc.perform(citizenship == null ? request : request.param("citizenship", citizenship));
    }
}
