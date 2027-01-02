package com.amywhere.flight;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.amywhere.common.Maybe;
import com.amywhere.common.Missing;
import com.amywhere.common.TripDates;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;

class FareServiceTest {

    private static final Route ROUTE = new Route("BAK", "IST");
    private static final TripDates TRIP =
            new TripDates(LocalDate.parse("2027-02-10"), LocalDate.parse("2027-02-14"));
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2027-01-10T10:00:00Z"), ZoneId.of("Asia/Baku"));

    private final TravelpayoutsClient source = mock();
    private final FareStore store = mock();
    private final FareService service = new FareService(source, store, new FareProperties(
            "http://localhost", "", "", Duration.ofMinutes(15), Duration.ofHours(3), 7, 14, 3, false,
            Duration.ZERO, 12, List.of()), CLOCK);

    @Test
    void quotesTheCheapestAndTheCheapestDirectFareWithOneRequest() {
        Fare cheapest = fare(300, 0, 1, "2027-01-09");
        Fare direct = fare(400, 0, 0, "2027-01-09");
        when(source.findByDates(any(), any(), any())).thenReturn(List.of(
                fare(500, 0, 0, "2027-01-09"), direct, fare(100, 0, 0, "2027-01-02"), cheapest));

        assertThat(service.quote(ROUTE, TRIP)).isEqualTo(new FareQuote(Maybe.of(cheapest), direct));
        assertThat(service.findConfirmed(ROUTE, TRIP)).contains(cheapest);
        verify(source, times(1)).findByDates(any(), any(), any());
    }

    @Test
    void saysThatThereIsNoFare() {
        when(source.findByDates(any(), any(), any())).thenReturn(List.of());

        assertThat(service.quote(ROUTE, TRIP)).isEqualTo(new FareQuote(Maybe.missing(Missing.NO_FARE), null));
    }

    @Test
    void quotesTheStoredFareWhenTheSourceIsDown() {
        when(source.findByDates(any(), any(), any())).thenThrow(new FareSourceException("down", null));
        when(store.find(any(), any(), any())).thenReturn(Optional.empty());
        assertThat(service.quote(ROUTE, TRIP))
                .isEqualTo(new FareQuote(Maybe.missing(Missing.SOURCE_UNAVAILABLE), null));

        Fare stored = fare(400, 0, 0, "2027-01-09");
        when(store.find(any(), any(), any())).thenReturn(Optional.of(stored));
        assertThat(service.quote(ROUTE, TRIP)).isEqualTo(new FareQuote(Maybe.of(stored), stored));
    }

    @Test
    void remembersThatPopularDirectionsAreUnavailable() {
        when(source.findPopularDestinations("BAK")).thenThrow(new FareSourceException("down", null));
        when(source.findPopularDestinations("TBS")).thenReturn(Set.of("IST"));
        PopularDirections popular = new PopularDirections(source, CLOCK);

        assertThat(popular.from("BAK")).isEmpty();
        assertThat(popular.from("BAK")).isEmpty();
        assertThat(popular.from("TBS")).contains(
                new PopularDirections.Popular(Set.of("IST"), LocalDate.parse("2027-01-10")));
        verify(source, times(1)).findPopularDestinations("BAK");
    }

    private static Fare fare(long price, int outbound, int back, String foundAt) {
        return new Fare(TRIP.departOn(), TRIP.returnOn(), price, outbound, back, LocalDate.parse(foundAt));
    }
}
