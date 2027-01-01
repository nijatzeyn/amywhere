package com.amywhere.exchangerate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.amywhere.PostgresTestConfiguration;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.web.client.ResourceAccessException;

@SpringBootTest
@Import(PostgresTestConfiguration.class)
class ExchangeRateRefreshJobTest {

    @Autowired
    private ExchangeRateRepository rates;

    @Autowired
    private Clock clock;

    private final CbarClient cbar = mock();

    @Test
    void replacesTodaysRatesAndKeepsThemWhenTheBankIsDown() {
        var job = new ExchangeRateRefreshJob(cbar, rates, clock);

        when(cbar.fetchAznPerUnit(any())).thenReturn(Map.of("EUR", new BigDecimal("1.9")));
        job.refresh();
        when(cbar.fetchAznPerUnit(any())).thenReturn(Map.of("EUR", new BigDecimal("2")));
        job.refresh();
        when(cbar.fetchAznPerUnit(any())).thenThrow(new ResourceAccessException("timeout"));
        assertThatCode(job::refresh).doesNotThrowAnyException();

        LocalDate today = LocalDate.now(clock);
        assertThat(rates.findNewestFirst(today, today)).singleElement()
                .satisfies(rate -> assertThat(rate.getAznPerUnit()).isEqualByComparingTo("2"));
    }
}
