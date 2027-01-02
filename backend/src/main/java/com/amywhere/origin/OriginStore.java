package com.amywhere.origin;

import com.amywhere.common.AppLocale;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
class OriginStore {

    private static final RowMapper<OriginCity> CITY = (row, number) -> new OriginCity(
            row.getString("iata"),
            row.getString("country_code"),
            Map.of(AppLocale.AZ, row.getString("name_az"), AppLocale.RU, row.getString("name_ru"),
                    AppLocale.EN, row.getString("name_en"), AppLocale.TR, row.getString("name_tr")),
            row.getInt("airport_count"));

    private final JdbcTemplate jdbc;

    OriginStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    List<OriginCity> findByCodes(List<String> codes) {
        return jdbc.query(
                "SELECT * FROM origin_city WHERE iata = ANY (?) ORDER BY array_position(?, iata::text)",
                CITY, codes.toArray(String[]::new), codes.toArray(String[]::new));
    }

    /**
     * Cities where a word of any name starts with the text. Order: exact code, full name, start of the
     * name, then cities with more airports.
     *
     * @param text from {@link SearchText}, so it has no wildcards
     */
    List<OriginCity> search(String text, int limit) {
        return jdbc.query("""
                SELECT * FROM origin_city
                WHERE iata = upper(?) OR search_text LIKE ? OR search_text LIKE ?
                ORDER BY iata = upper(?) DESC, search_text LIKE ? DESC, search_text LIKE ? DESC,
                         airport_count DESC, name_en, iata
                LIMIT ?
                """,
                CITY, text, "%|" + text + "%", "% " + text + "%",
                text, "%|" + text + "|%", "%|" + text + "%", limit);
    }

    Optional<Instant> lastRefresh() {
        return Optional.ofNullable(
                        jdbc.queryForObject("SELECT max(refreshed_at) FROM origin_city", OffsetDateTime.class))
                .map(OffsetDateTime::toInstant);
    }

    @Transactional
    public void replaceAll(Collection<OriginCity> cities, Instant now) {
        jdbc.update("DELETE FROM origin_city");
        OffsetDateTime refreshedAt = now.atOffset(ZoneOffset.UTC);
        jdbc.batchUpdate("""
                INSERT INTO origin_city (iata, country_code, name_az, name_ru, name_en, name_tr,
                                         airport_count, search_text, refreshed_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                """,
                cities.stream().map(city -> new Object[] {
                    city.iata(), city.countryCode(),
                    city.names().get(AppLocale.AZ), city.names().get(AppLocale.RU),
                    city.names().get(AppLocale.EN), city.names().get(AppLocale.TR),
                    city.airportCount(), searchText(city), refreshedAt
                }).toList());
    }

    private static String searchText(OriginCity city) {
        return Arrays.stream(AppLocale.values())
                .map(locale -> SearchText.simplify(city.names().get(locale)))
                .distinct()
                .collect(Collectors.joining("|", "|", "|"));
    }
}
