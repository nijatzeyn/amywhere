package com.amywhere.flight;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import com.amywhere.common.ApiException;
import com.amywhere.common.ErrorCode;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class TravelpayoutsClientTest {

    private static final Route ROUTE = new Route("BAK", "IST");
    private static final LocalDate DEPART = LocalDate.parse("2027-02-10");
    private static final LocalDate RETURN = LocalDate.parse("2027-02-14");

    private HttpServer server;
    private volatile int status = 200;
    private volatile String body;
    private volatile String query;
    private volatile String token;
    private TravelpayoutsClient client;

    @BeforeEach
    void startServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/", exchange -> {
            query = exchange.getRequestURI().getQuery();
            token = exchange.getRequestHeaders().getFirst("X-Access-Token");
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(status, bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        });
        server.start();
        client = new TravelpayoutsClient(new FareProperties(
                "http://localhost:" + server.getAddress().getPort(), "test-token", "",
                Duration.ofMinutes(15), Duration.ofHours(3), 7, 14, 3, false, Duration.ZERO, 12, List.of()));
    }

    @AfterEach
    void stopServer() {
        server.stop(0);
    }

    @Test
    void readsAFareAndUsesLocalDates() {
        body = answer(item("264", "2027-02-10T04:05:00+04:00", "2027-02-14T00:55:00+03:00",
                "/search/X?t=1&search_date=01012027&expected_price=264"));

        assertThat(client.findByDates(ROUTE, DEPART, RETURN))
                .containsExactly(new Fare(DEPART, RETURN, 264, 0, 1, LocalDate.parse("2027-01-01")));
        assertThat(query).contains("origin=BAK", "destination=IST", "departure_at=2027-02-10",
                "return_at=2027-02-14", "one_way=false", "currency=azn");
        assertThat(token).isEqualTo("test-token");
    }

    @Test
    void ignoresOtherDatesInAnExactSearch() {
        body = answer(item("264", "2027-02-11T04:05:00+04:00", "2027-02-14T00:55:00+03:00",
                "/search/X?search_date=01012027"));

        assertThat(client.findByDates(ROUTE, DEPART, RETURN)).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"/search/X?t=1", "/search/X?search_date=99992027", "/search/X?search_date=1"})
    void dropsAFareWhoseAgeCannotBeProven(String link) {
        body = answer(item("264", "2027-02-10T04:05:00+04:00", "2027-02-14T00:55:00+03:00", link));

        assertThat(client.findByDates(ROUTE, DEPART, RETURN)).isEmpty();
    }

    @ParameterizedTest
    @CsvSource({"bad request: unknown location code `XQX`", "bad request: airport KVD: not flightable"})
    void reportsAnUnknownOrigin(String error) {
        status = 400;
        body = "{\"error\":\"" + error + "\",\"data\":null,\"success\":false}";

        assertThatExceptionOfType(ApiException.class)
                .isThrownBy(() -> client.findByDates(ROUTE, DEPART, RETURN))
                .satisfies(e -> assertThat(e.body().code()).isEqualTo(ErrorCode.ORIGIN_NOT_FOUND));
    }

    @ParameterizedTest
    @CsvSource(delimiter = ';', value = {
        "429;{}", "500;{}", "401;{}", "400;{\"error\":\"other\"}", "200;{\"success\":false,\"data\":null}", "200;<html>"
    })
    void treatsEverythingElseAsUnavailable(int status, String body) {
        this.status = status;
        this.body = body;

        assertThatExceptionOfType(FareSourceException.class)
                .isThrownBy(() -> client.findByDates(ROUTE, DEPART, RETURN));
    }

    @Test
    void readsPopularDestinations() {
        body = "{\"success\":true,\"data\":{\"IST\":{\"price\":154},\"MOW\":{\"price\":225}}}";
        assertThat(client.findPopularDestinations("BAK")).containsExactlyInAnyOrder("IST", "MOW");
        assertThat(query).contains("origin=BAK");

        status = 500;
        assertThatExceptionOfType(FareSourceException.class)
                .isThrownBy(() -> client.findPopularDestinations("BAK"));
    }

    private static String answer(String item) {
        return "{\"success\":true,\"currency\":\"azn\",\"data\":[" + item + "]}";
    }

    private static String item(String price, String departure, String returning, String link) {
        return """
                {"price":%s,"departure_at":"%s","return_at":"%s","transfers":0,"return_transfers":1,
                 "link":"%s","airline":"PC","gate":"x"}""".formatted(price, departure, returning, link);
    }
}
