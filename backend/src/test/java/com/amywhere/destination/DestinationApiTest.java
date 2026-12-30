package com.amywhere.destination;

import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.blankOrNullString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.amywhere.PostgresTestConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresTestConfiguration.class)
class DestinationApiTest {

    @Autowired
    private MockMvc mvc;

    @ParameterizedTest
    @CsvSource({"az,Qahirə,Misir", "ru,Каир,Египет", "en,Cairo,Egypt", "tr,Kahire,Mısır"})
    void listsAllDestinationsInTheRequestedLanguage(String locale, String city, String country) throws Exception {
        mvc.perform(get("/v1/destinations").param("locale", locale))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(14))
                .andExpect(jsonPath("$[*].city").value(everyItem(not(blankOrNullString()))))
                .andExpect(jsonPath("$[?(@.id == 'cairo')].city").value(city))
                .andExpect(jsonPath("$[?(@.id == 'cairo')].country").value(country))
                .andExpect(jsonPath("$[?(@.id == 'cairo')].countryCode").value("EG"))
                .andExpect(jsonPath("$[?(@.id == 'cairo')].iata").value("CAI"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"de", "az-AZ", ""})
    void rejectsUnsupportedLocale(String locale) throws Exception {
        mvc.perform(get("/v1/destinations").param("locale", locale))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"))
                .andExpect(jsonPath("$.fields.locale").value("INVALID_INPUT"));
    }

    @Test
    void requiresLocale() throws Exception {
        mvc.perform(get("/v1/destinations"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.locale").value("INVALID_INPUT"));
    }

    @Test
    void keepsTheStatusOfUnknownPathAndWrongMethod() throws Exception {
        mvc.perform(get("/v1/unknown")).andExpect(status().isNotFound());
        mvc.perform(post("/v1/destinations")).andExpect(status().isMethodNotAllowed());
    }

    @Test
    void publishesTheApiDescriptionAndHealth() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/v1/destinations'].get").exists())
                .andExpect(jsonPath("$.paths['/v1/destinations'].get.parameters[0].schema.enum[0]").value("az"));
        mvc.perform(get("/actuator/health")).andExpect(status().isOk());
    }
}
