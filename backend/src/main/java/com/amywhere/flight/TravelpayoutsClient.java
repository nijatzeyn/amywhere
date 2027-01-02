package com.amywhere.flight;

import com.amywhere.common.ApiException;
import com.amywhere.common.ErrorCode;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.http.HttpClient;
import java.time.DateTimeException;
import java.time.Duration;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/** Travelpayouts Data API. It serves fares other people found recently, not live ones. */
@Component
class TravelpayoutsClient {

    private static final Pattern SEARCH_DATE = Pattern.compile("[?&]search_date=(\\d{8})(?:&|$)");
    private static final DateTimeFormatter SEARCH_DATE_FORMAT = DateTimeFormatter.ofPattern("ddMMyyyy");

    private final RestClient http;

    TravelpayoutsClient(FareProperties properties) {
        var requests = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build());
        requests.setReadTimeout(Duration.ofSeconds(4));
        RestClient.Builder builder =
                RestClient.builder().baseUrl(properties.sourceUrl()).requestFactory(requests);
        if (!properties.token().isBlank()) {
            builder.defaultHeader("X-Access-Token", properties.token());
        }
        this.http = builder.build();
    }

    /** All fares known for these exact dates. */
    List<Fare> findByDates(Route route, LocalDate departOn, LocalDate returnOn) {
        return find(route, departOn.toString(), returnOn.toString()).stream()
                .filter(fare -> fare.departOn().equals(departOn) && fare.returnOn().equals(returnOn))
                .toList();
    }

    /** The cheapest fare of every pair of dates in these months. */
    List<Fare> findByMonths(Route route, MonthPair months) {
        return find(route, months.departure().toString(), months.returning().toString());
    }

    /** City codes of the directions the source lists as popular. */
    Set<String> findPopularDestinations(String origin) {
        try {
            PopularResponse response = http.get()
                    .uri(uri -> uri.path("/v1/city-directions")
                            .queryParam("origin", origin)
                            .queryParam("currency", "azn")
                            .build())
                    .retrieve()
                    .body(PopularResponse.class);
            if (response == null || !response.success() || response.data() == null) {
                throw new FareSourceException("The source sent an unusable list of directions", null);
            }
            return Set.copyOf(response.data().keySet());
        } catch (RestClientException e) {
            throw new FareSourceException("The list of directions is unavailable", e);
        }
    }

    private List<Fare> find(Route route, String departure, String returning) {
        try {
            Response response = http.get()
                    .uri(uri -> uri.path("/aviasales/v3/prices_for_dates")
                            .queryParam("origin", route.origin())
                            .queryParam("destination", route.destination())
                            .queryParam("departure_at", departure)
                            .queryParam("return_at", returning)
                            .queryParam("one_way", "false")
                            .queryParam("currency", "azn")
                            .queryParam("sorting", "price")
                            .queryParam("limit", 1000)
                            .build())
                    .retrieve()
                    .body(Response.class);
            if (response == null || !response.success() || response.data() == null) {
                throw new FareSourceException("The fare source sent an unusable answer", null);
            }
            return response.data().stream().map(Item::toFare).flatMap(Optional::stream).toList();
        } catch (HttpClientErrorException.BadRequest e) {
            String body = e.getResponseBodyAsString();
            if (body.contains("unknown location code") || body.contains("not flightable")) {
                // Destinations are our own fixed list, so only the origin can be unknown.
                throw ApiException.notFound(ErrorCode.ORIGIN_NOT_FOUND, "The fare source does not know this origin");
            }
            throw new FareSourceException("The fare source refused the request", e);
        } catch (RestClientException e) {
            throw new FareSourceException("The fare source is unavailable", e);
        }
    }

    private record PopularResponse(boolean success, Map<String, Object> data) {
    }

    private record Response(boolean success, List<Item> data) {
    }

    private record Item(
            BigDecimal price,
            @JsonProperty("departure_at") String departureAt,
            @JsonProperty("return_at") String returnAt,
            Integer transfers,
            @JsonProperty("return_transfers") Integer returnTransfers,
            String link) {

        /** Empty if a field we show is missing: an unproven price age must not be displayed. */
        Optional<Fare> toFare() {
            if (price == null || price.signum() <= 0 || departureAt == null || returnAt == null
                    || transfers == null || returnTransfers == null || link == null) {
                return Optional.empty();
            }
            Matcher searchDate = SEARCH_DATE.matcher(link);
            if (!searchDate.find()) {
                return Optional.empty();
            }
            try {
                return Optional.of(new Fare(
                        OffsetDateTime.parse(departureAt).toLocalDate(),
                        OffsetDateTime.parse(returnAt).toLocalDate(),
                        Math.max(1, price.setScale(0, RoundingMode.HALF_UP).longValueExact()),
                        transfers,
                        returnTransfers,
                        LocalDate.parse(searchDate.group(1), SEARCH_DATE_FORMAT)));
            } catch (DateTimeException e) {
                return Optional.empty();
            }
        }
    }
}
