package com.amywhere.origin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.amywhere.PostgresTestConfiguration;
import com.amywhere.common.AppLocale;
import com.sun.net.httpserver.HttpServer;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresTestConfiguration.class)
@Transactional   // puts the seeded rows back
class OriginApiTest {

    private static final Instant NOW = Instant.parse("2027-01-01T10:00:00Z");

    @Autowired
    private MockMvc mvc;

    @Autowired
    private OriginStore store;

    @Test
    void returnsTheMainOriginsWithoutAQuery() throws Exception {
        search("", "az").andExpect(status().isOk())
                .andExpect(jsonPath("$[*].iata").value(contains("BAK", "TBS", "IST", "MOW")))
                .andExpect(jsonPath("$[0].city").value("Bakı"))
                .andExpect(jsonPath("$[0].country").value("Azərbaycan"))
                .andExpect(jsonPath("$[0].countryCode").value("AZ"))
                .andExpect(jsonPath("$[0].nameLocale").value("az"));
    }

    @ParameterizedTest
    @CsvSource({"BAKI,BAK", "bakü,BAK", "баку,BAK", "Tiflis,TBS", "стам,IST", "mow,MOW"})
    void findsACityByItsNameInAnyLanguage(String query, String iata) throws Exception {
        search(query, "en").andExpect(jsonPath("$[*].iata").value(contains(iata)));
    }

    @ParameterizedTest
    @CsvSource({"%", "_", "|", "xyzxyz"})
    void findsNothingForOtherText(String query) throws Exception {
        search(query, "en").andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void putsTheExactCodeFirstAndBigCitiesBeforeSmallOnes() throws Exception {
        store.replaceAll(List.of(
                city("YXU", "CA", "London", 1), city("LON", "GB", "London", 6), city("ELS", "ZA", "East London", 1),
                city("LDY", "GB", "Londonderry", 1), city("XXX", "US", "Lon", 1)), NOW);

        search("london", "en").andExpect(jsonPath("$[*].iata").value(contains("LON", "YXU", "LDY", "ELS")));
        search("lon", "en").andExpect(jsonPath("$[0].iata").value("LON")).andExpect(jsonPath("$[1].iata").value("XXX"));
        search("london", "ru").andExpect(jsonPath("$[0].nameLocale").value("en"))
                .andExpect(jsonPath("$[0].country").value("Великобритания"));
    }

    @Test
    void returnsAtMostTenCities() throws Exception {
        store.replaceAll(manyCities(30), NOW);
        search("city", "en").andExpect(jsonPath("$", hasSize(10)));
    }

    @Test
    void refreshesOnceAWeekAndIgnoresABrokenList() {
        CityListClient client = mock();
        when(client.fetch()).thenReturn(manyCities(5)).thenReturn(manyCities(1000)).thenThrow(new RuntimeException());

        job(client, NOW).refresh();
        assertThat(store.search("baki", 1)).hasSize(1);
        job(client, NOW).refresh();
        assertThat(store.search("baki", 1)).isEmpty();
        job(client, NOW.plus(Duration.ofDays(6))).refresh();
        verify(client, times(2)).fetch();
        job(client, NOW.plus(Duration.ofDays(8))).refresh();
        verify(client, times(3)).fetch();
        assertThat(store.search("city", 1)).hasSize(1);
    }

    @Test
    void readsCitiesWithFlightsAndFallsBackToEnglish() throws Exception {
        Map<String, String> answers = Map.of(
                "/data/en/airports.json", """
                        [{"city_code":"LON","iata_type":"airport","flightable":true},
                         {"city_code":"LON","iata_type":"airport","flightable":true},
                         {"city_code":"LON","iata_type":"railway","flightable":true},
                         {"city_code":"OLD","iata_type":"airport","flightable":false}]""",
                "/data/en/cities.json", """
                        [{"code":"LON","name":"London","country_code":"GB","coordinates":{"lat":1}},
                         {"code":"OLD","name":"Old","country_code":"GB"}]""",
                "/data/az/cities.json", "[{\"code\":\"LON\",\"name\":null}]",
                "/data/ru/cities.json", "[{\"code\":\"LON\",\"name\":\"Лондон\"}]",
                "/data/tr/cities.json", "[]");
        HttpServer server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/", exchange -> {
            byte[] body = answers.get(exchange.getRequestURI().getPath()).getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();
        try {
            assertThat(new CityListClient("http://localhost:" + server.getAddress().getPort()).fetch())
                    .containsExactly(new OriginCity("LON", "GB", Map.of(AppLocale.AZ, "London",
                            AppLocale.RU, "Лондон", AppLocale.EN, "London", AppLocale.TR, "London"), 2));
        } finally {
            server.stop(0);
        }
    }

    private ResultActions search(String query, String locale) throws Exception {
        return mvc.perform(get("/v1/origins").param("query", query).param("locale", locale));
    }

    private OriginRefreshJob job(CityListClient client, Instant now) {
        return new OriginRefreshJob(client, store, Clock.fixed(now, ZoneOffset.UTC));
    }

    private static List<OriginCity> manyCities(int count) {
        return IntStream.range(0, count)
                .mapToObj(i -> city("%03d".formatted(i), "GB", "City " + i, 1))
                .toList();
    }

    private static OriginCity city(String iata, String country, String name, int airports) {
        return new OriginCity(iata, country, Map.of(AppLocale.AZ, name, AppLocale.RU, name,
                AppLocale.EN, name, AppLocale.TR, name), airports);
    }
}
