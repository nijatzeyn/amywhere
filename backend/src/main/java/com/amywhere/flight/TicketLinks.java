package com.amywhere.flight;

import com.amywhere.common.TripDates;
import java.time.format.DateTimeFormatter;
import org.springframework.stereotype.Component;
import org.springframework.web.util.UriComponentsBuilder;

/** Links to the search page of the ticket site. They carry the route, the dates and our marker only. */
@Component
class TicketLinks {

    private static final DateTimeFormatter DAY_MONTH = DateTimeFormatter.ofPattern("ddMM");

    private final String marker;

    TicketLinks(FareProperties properties) {
        this.marker = properties.marker();
    }

    String search(Route route, TripDates trip) {
        String search = route.origin() + DAY_MONTH.format(trip.departOn())
                + route.destination() + DAY_MONTH.format(trip.returnOn()) + "1";   // 1 adult
        var link = UriComponentsBuilder.fromUriString("https://www.aviasales.com/search/{search}");
        if (!marker.isBlank()) {
            link.queryParam("marker", "{marker}");
            return link.encode().buildAndExpand(search, marker).toUriString();
        }
        return link.encode().buildAndExpand(search).toUriString();
    }
}
