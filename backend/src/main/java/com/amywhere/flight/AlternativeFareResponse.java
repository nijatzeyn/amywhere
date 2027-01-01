package com.amywhere.flight;

import com.amywhere.common.Money;
import com.amywhere.common.WarningLevel;
import java.time.LocalDate;

/** {@code visaWarningLevel} is null without a citizenship or a visa rule. */
public record AlternativeFareResponse(
        LocalDate departOn,
        LocalDate returnOn,
        Money price,
        LocalDate foundAt,
        int outboundTransfers,
        int returnTransfers,
        WarningLevel visaWarningLevel) {

    static AlternativeFareResponse from(Fare fare, WarningLevel visaWarningLevel) {
        return new AlternativeFareResponse(
                fare.departOn(), fare.returnOn(), Money.azn(fare.priceAzn()),
                fare.foundAt(), fare.outboundTransfers(), fare.returnTransfers(), visaWarningLevel);
    }
}
