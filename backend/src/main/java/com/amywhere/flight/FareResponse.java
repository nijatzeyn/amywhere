package com.amywhere.flight;

import com.amywhere.common.Money;
import java.time.LocalDate;

public record FareResponse(
        LocalDate departOn,
        LocalDate returnOn,
        Money price,
        LocalDate foundAt,
        int outboundTransfers,
        int returnTransfers) {

    public static FareResponse from(Fare fare) {
        return new FareResponse(
                fare.departOn(), fare.returnOn(), Money.azn(fare.priceAzn()),
                fare.foundAt(), fare.outboundTransfers(), fare.returnTransfers());
    }
}
