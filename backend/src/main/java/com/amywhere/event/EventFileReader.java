package com.amywhere.event;

import static com.amywhere.content.ContentRow.check;

import com.amywhere.content.ContentFiles;
import com.amywhere.content.ContentRow;
import com.amywhere.content.Translations;
import java.io.IOException;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.core.io.Resource;

/** Reads and checks the two event files. The columns are described in the README. */
class EventFileReader {

    static final String EVENTS = "events.csv";
    static final String TRANSLATIONS = "event_translations.csv";

    private EventFileReader() {
    }

    static List<Event> read(Resource directory, Set<String> destinationIds) throws IOException {
        ContentFiles files = new ContentFiles(directory);
        Translations<Event.Text> texts = Translations.read(files, TRANSLATIONS, "event_id", row ->
                new Event.Text(row.required("name"), row.optional("description"), row.optional("note")));
        Map<String, Event> events = new LinkedHashMap<>();
        files.forEachRow(EVENTS, row -> {
            Event event = event(row, destinationIds, texts);
            check(events.put(event.id(), event) == null, "duplicate event_id " + event.id());
        });
        texts.checkAgainst(events.keySet(), files);
        files.failOnProblems();
        return List.copyOf(events.values());
    }

    private static Event event(ContentRow row, Set<String> destinationIds, Translations<Event.Text> texts) {
        String id = row.requiredId("event_id");
        LocalDate from = row.optionalDate("starts_on");
        LocalDate to = row.optionalDate("ends_on");
        check((from == null) == (to == null), "starts_on and ends_on must be both filled or both empty");
        check(from == null || !to.isBefore(from), "ends_on is before starts_on");
        return new Event(
                id, row.requiredOneOf("destination_id", destinationIds), from, to, row.source(), texts.of(id));
    }
}
