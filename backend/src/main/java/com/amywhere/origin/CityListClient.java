package com.amywhere.origin;

import com.amywhere.common.AppLocale;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/** City and airport lists of Travelpayouts. They need no token and are a few megabytes each. */
@Component
class CityListClient {

    private final RestClient http;

    CityListClient(@Value("${amywhere.fare.source-url}") String sourceUrl) {
        var requests = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build());
        requests.setReadTimeout(Duration.ofSeconds(60));
        this.http = RestClient.builder().baseUrl(sourceUrl).requestFactory(requests).build();
    }

    /** Cities that have an airport with flights and an English name. */
    List<OriginCity> fetch() {
        Map<String, Long> airports = Arrays.stream(get("/data/en/airports.json", Airport[].class))
                .filter(airport -> airport.flightable() && "airport".equals(airport.type()) && airport.cityCode() != null)
                .collect(Collectors.groupingBy(Airport::cityCode, Collectors.counting()));
        Map<AppLocale, Map<String, String>> names = new EnumMap<>(AppLocale.class);
        for (AppLocale locale : AppLocale.values()) {
            if (locale != AppLocale.EN) {
                names.put(locale, Arrays.stream(cities(locale))
                        .filter(city -> isText(city.name()))
                        .collect(Collectors.toMap(City::code, City::name, (first, second) -> first)));
            }
        }
        return Arrays.stream(cities(AppLocale.EN))
                .filter(city -> airports.containsKey(city.code()) && isText(city.name()))
                .filter(city -> city.countryCode() != null && city.countryCode().length() == 2)
                .map(city -> new OriginCity(
                        city.code(), city.countryCode(), namesOf(city, names), airports.get(city.code()).intValue()))
                .toList();
    }

    private static Map<AppLocale, String> namesOf(City city, Map<AppLocale, Map<String, String>> translated) {
        Map<AppLocale, String> names = new EnumMap<>(AppLocale.class);
        for (AppLocale locale : AppLocale.values()) {
            names.put(locale, translated.getOrDefault(locale, Map.of()).getOrDefault(city.code(), city.name()));
        }
        return names;
    }

    private City[] cities(AppLocale locale) {
        return get("/data/" + locale.code() + "/cities.json", City[].class);
    }

    private <T> T get(String path, Class<T> type) {
        T body = http.get().uri(path).retrieve().body(type);
        if (body == null) {
            throw new IllegalStateException("Empty answer for " + path);
        }
        return body;
    }

    private static boolean isText(String value) {
        return value != null && !value.isBlank();
    }

    private record City(String code, String name, @JsonProperty("country_code") String countryCode) {
    }

    private record Airport(
            @JsonProperty("city_code") String cityCode, @JsonProperty("iata_type") String type, boolean flightable) {
    }
}
