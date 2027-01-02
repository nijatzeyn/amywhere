package com.amywhere.event;

import com.amywhere.common.AmywhereProperties;
import com.amywhere.common.AppLocale;
import com.amywhere.common.TripDates;
import com.amywhere.content.ContentFiles;
import com.amywhere.destination.DestinationService;
import java.io.IOException;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import org.springframework.stereotype.Service;

/** Events, kept in memory. Invalid files stop the startup. */
@Service
public class EventService {

    private static final Logger log = LoggerFactory.getLogger(EventService.class);

    private final Map<String, List<Event>> eventsByCity;
    private final AmywhereProperties properties;
    private final Clock clock;

    EventService(
            ResourceLoader resources, AmywhereProperties properties, DestinationService destinations, Clock clock)
            throws IOException {
        Resource directory = resources.getResource(properties.contentLocation());
        List<Event> events = List.of();
        if (ContentFiles.exists(directory, EventFileReader.EVENTS)) {
            events = EventFileReader.read(directory, destinations.findAllIds());
        } else {
            log.warn("There is no {}", EventFileReader.EVENTS);
        }
        this.eventsByCity = events.stream().collect(Collectors.groupingBy(Event::destinationId));
        this.properties = properties;
        this.clock = clock;
    }

    /**
     * Events during the trip and then those close to it, nearest first. Null if nobody has collected the
     * events of this city yet, which is not the same as no events.
     */
    public List<EventResponse> find(String destinationId, TripDates trip, AppLocale locale) {
        List<Event> events = eventsByCity.get(destinationId);
        if (events == null) {
            return null;
        }
        LocalDate today = LocalDate.now(clock);
        LocalDate staleBefore = today.minusDays(properties.contentStaleAfterDays());
        return events.stream()
                .filter(event -> event.startsOn() != null && !event.endsOn().isBefore(today))
                .filter(event -> Math.abs(event.shiftDays(trip)) <= properties.eventWindowDays())
                .sorted(Comparator.<Event>comparingInt(event -> Math.abs(event.shiftDays(trip)))
                        .thenComparing(Event::startsOn)
                        .thenComparing(Event::id))
                .map(event -> EventResponse.from(event, trip, locale, staleBefore))
                .toList();
    }
}
