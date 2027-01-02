package com.amywhere.event;

import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import com.amywhere.content.InvalidContentException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.core.io.FileSystemResource;

class EventFileReaderTest {

    @TempDir
    private Path directory;

    @Test
    void reportsEveryProblemAtOnce() throws IOException {
        Files.writeString(directory.resolve("events.csv"), """
                event_id,destination_id,starts_on,ends_on,source_url,checked_at,status
                Bad Id,rome,,,https://e.com,2026-12-30,confirmed
                a,atlantis,,,https://e.com,2026-12-30,confirmed
                b,rome,2027-01-01,,https://e.com,2026-12-30,confirmed
                c,rome,2027-01-02,2027-01-01,https://e.com,2026-12-30,confirmed
                d,rome,,,https://e.com,2026-12-30,confirmed
                d,rome,,,https://e.com,2026-12-30,confirmed
                """);
        Files.writeString(directory.resolve("event_translations.csv"), """
                event_id,locale,name,description,note
                d,az,Ad,,
                d,az,Ad,,
                d,ru,,,
                z,en,Name,,
                """);

        assertThatExceptionOfType(InvalidContentException.class)
                .isThrownBy(() -> EventFileReader.read(new FileSystemResource(directory + "/"), Set.of("rome")))
                .withMessageContaining("events.csv, row 1: event_id must look like")
                .withMessageContaining("row 2: unknown destination_id atlantis")
                .withMessageContaining("row 3: starts_on and ends_on must be both")
                .withMessageContaining("row 4: ends_on is before starts_on")
                .withMessageContaining("row 6: duplicate event_id d")
                .withMessageContaining("event_translations.csv, row 2: duplicate translation")
                .withMessageContaining("row 3: name is empty")
                .withMessageContaining("d: no 'tr' translation")
                .withMessageContaining("unknown id z");
    }
}
