package com.amywhere.flight;

import com.amywhere.common.TripDates;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Fares in the database. Plain SQL, because a month is replaced as one batch of up to 1000 rows. */
@Repository
class FareStore {

    private static final String INSERT = """
            INSERT INTO fare (origin, destination, depart_on, return_on,
                              price_azn, outbound_transfers, return_transfers, found_at, confirmed_at)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
            ON CONFLICT (origin, destination, depart_on, return_on)
            """;

    private static final String INSERT_IF_ABSENT = INSERT + "DO NOTHING";

    private static final String UPSERT = INSERT + """
            DO UPDATE
            SET price_azn = excluded.price_azn, outbound_transfers = excluded.outbound_transfers,
                return_transfers = excluded.return_transfers, found_at = excluded.found_at,
                confirmed_at = excluded.confirmed_at
            """;

    private static final RowMapper<Fare> FARE = (row, number) -> new Fare(
            row.getObject("depart_on", LocalDate.class),
            row.getObject("return_on", LocalDate.class),
            row.getLong("price_azn"),
            row.getInt("outbound_transfers"),
            row.getInt("return_transfers"),
            row.getObject("found_at", LocalDate.class));

    private final JdbcTemplate jdbc;

    FareStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Keeps fares confirmed after {@code keepConfirmedAfter}: an exact answer beats a month answer. */
    @Transactional
    public void replaceMonth(
            Route route, MonthPair months, List<Fare> fares, Instant now, Instant keepConfirmedAfter) {
        jdbc.update("""
                DELETE FROM fare WHERE origin = ? AND destination = ?
                AND depart_on BETWEEN ? AND ? AND return_on BETWEEN ? AND ?
                AND (confirmed_at IS NULL OR confirmed_at <= ?)
                """,
                route.origin(), route.destination(),
                months.departure().atDay(1), months.departure().atEndOfMonth(),
                months.returning().atDay(1), months.returning().atEndOfMonth(),
                keepConfirmedAfter.atOffset(ZoneOffset.UTC));
        // Sorted, so that two requests storing the same month cannot deadlock.
        List<Object[]> rows = fares.stream()
                .sorted(Comparator.comparing(Fare::departOn).thenComparing(Fare::returnOn))
                .map(fare -> row(route, fare, null))
                .toList();
        jdbc.batchUpdate(INSERT_IF_ABSENT, rows);
        jdbc.update("""
                INSERT INTO fare_month (origin, destination, depart_month, return_month, refreshed_at)
                VALUES (?, ?, ?, ?, ?)
                ON CONFLICT (origin, destination, depart_month, return_month) DO UPDATE
                SET refreshed_at = excluded.refreshed_at
                """,
                route.origin(), route.destination(),
                months.departure().atDay(1), months.returning().atDay(1), now.atOffset(ZoneOffset.UTC));
    }

    /** An exact-date answer is more reliable than a month answer, also when it found nothing. */
    @Transactional
    public void replaceExact(Route route, TripDates trip, Optional<Fare> fare, Instant now) {
        if (fare.isPresent()) {
            jdbc.update(UPSERT, row(route, fare.get(), now.atOffset(ZoneOffset.UTC)));
        } else {
            jdbc.update(
                    "DELETE FROM fare WHERE origin = ? AND destination = ? AND depart_on = ? AND return_on = ?",
                    route.origin(), route.destination(), trip.departOn(), trip.returnOn());
        }
    }

    Optional<Fare> find(Route route, TripDates trip, LocalDate oldestFoundAt) {
        return jdbc.query("""
                SELECT * FROM fare WHERE origin = ? AND destination = ?
                AND depart_on = ? AND return_on = ? AND found_at >= ?
                """,
                FARE, route.origin(), route.destination(), trip.departOn(), trip.returnOn(), oldestFoundAt)
                .stream().findFirst();
    }

    /** Fares with the given trip length, cheapest first. */
    List<Fare> findByLength(Route route, LocalDate from, LocalDate to, int nights, LocalDate oldestFoundAt) {
        return jdbc.query("""
                SELECT * FROM fare WHERE origin = ? AND destination = ?
                AND depart_on BETWEEN ? AND ? AND return_on = depart_on + ? AND found_at >= ?
                ORDER BY price_azn, depart_on
                """,
                FARE, route.origin(), route.destination(), from, to, nights, oldestFoundAt);
    }

    boolean isFresh(Route route, MonthPair months, Instant refreshedAfter) {
        return Boolean.TRUE.equals(jdbc.queryForObject("""
                SELECT EXISTS (SELECT 1 FROM fare_month WHERE origin = ? AND destination = ?
                AND depart_month = ? AND return_month = ? AND refreshed_at > ?)
                """,
                Boolean.class, route.origin(), route.destination(),
                months.departure().atDay(1), months.returning().atDay(1),
                refreshedAfter.atOffset(ZoneOffset.UTC)));
    }

    @Transactional
    public void deletePast(LocalDate today) {
        jdbc.update("DELETE FROM fare WHERE depart_on < ?", today);
        jdbc.update("DELETE FROM fare_month WHERE depart_month < ?", YearMonth.from(today).atDay(1));
    }

    private static Object[] row(Route route, Fare fare, OffsetDateTime confirmedAt) {
        return new Object[] {
            route.origin(), route.destination(), fare.departOn(), fare.returnOn(),
            fare.priceAzn(), fare.outboundTransfers(), fare.returnTransfers(), fare.foundAt(),
            confirmedAt
        };
    }
}
