package com.amywhere.exchangerate;

import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
public class ExchangeRate {

    @Embeddable
    public record Key(String currency, LocalDate rateDate) implements Serializable {
    }

    @EmbeddedId
    private Key key;

    private BigDecimal aznPerUnit;

    protected ExchangeRate() {
        // for JPA
    }

    public ExchangeRate(String currency, LocalDate rateDate, BigDecimal aznPerUnit) {
        this.key = new Key(currency, rateDate);
        this.aznPerUnit = aznPerUnit;
    }

    String getCurrency() {
        return key.currency();
    }

    BigDecimal getAznPerUnit() {
        return aznPerUnit;
    }
}
