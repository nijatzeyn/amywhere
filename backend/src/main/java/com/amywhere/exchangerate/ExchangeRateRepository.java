package com.amywhere.exchangerate;

import java.time.LocalDate;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface ExchangeRateRepository extends JpaRepository<ExchangeRate, ExchangeRate.Key> {

    @Query("""
            select r from ExchangeRate r
            where r.key.rateDate between :from and :to
            order by r.key.rateDate desc
            """)
    List<ExchangeRate> findNewestFirst(LocalDate from, LocalDate to);
}
