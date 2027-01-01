package com.amywhere.flight;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.amywhere.destination.Destination;
import com.amywhere.destination.DestinationService;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class FareRefreshJobTest {

    private final FareService fares = mock();
    private final FareStore store = mock();
    private final DestinationService destinations = mock();
    private final Clock clock = Clock.fixed(Instant.parse("2027-12-15T10:00:00Z"), ZoneId.of("Asia/Baku"));
    private final FareRefreshJob job = new FareRefreshJob(fares, store, destinations,
            new FareProperties("", "", "", Duration.ZERO, Duration.ZERO, 7, 14, 3, true, Duration.ZERO, 2,
                    List.of("BAK", "IST")),
            clock);

    @BeforeEach
    void setDestinations() {
        when(destinations.findAll()).thenReturn(
                List.of(new Destination("istanbul", "TR", "IST"), new Destination("paris", "FR", "PAR")));
    }

    @Test
    void loadsEveryRouteAndMonthExceptACityToItself() throws InterruptedException {
        job.refresh();

        verify(store).deletePast(LocalDate.parse("2027-12-15"));
        verify(fares, times(3 * 2 * 2)).refreshMonth(any(), any());
        verify(fares).refreshMonth(
                new Route("BAK", "PAR"), new MonthPair(YearMonth.of(2027, 12), YearMonth.of(2028, 1)));
        verify(fares, never()).refreshMonth(
                new Route("IST", "IST"), new MonthPair(YearMonth.of(2027, 12), YearMonth.of(2027, 12)));
    }

    @Test
    void stopsWhenTheSourceKeepsFailing() throws InterruptedException {
        doThrow(new FareSourceException("down", null)).when(fares).refreshMonth(any(), any());

        job.refresh();

        verify(fares, times(5)).refreshMonth(any(), any());
    }
}
