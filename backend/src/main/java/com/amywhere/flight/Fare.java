package com.amywhere.flight;

import java.time.LocalDate;

/** Return ticket for one adult. {@code foundAt} is the day the source last saw this price. */
public record Fare(
        LocalDate departOn,
        LocalDate returnOn,
        long priceAzn,
        int outboundTransfers,
        int returnTransfers,
        LocalDate foundAt) {
}
