package com.amywhere.place;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import com.amywhere.content.InvalidContentException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;

class PlaceFileReaderTest {

    @TempDir
    private Path directory;

    @BeforeEach
    void writeValidFiles() throws IOException {
        write("places.csv", """
                place_id,destination_id,kind,map_query,check_before_visit,source_url,checked_at,status
                par-tower,paris,famous,Tower,false,https://example.com,2026-12-30,unconfirmed
                """);
        write("place_translations.csv", """
                place_id,locale,name,description,note
                par-tower,az,Qala,"Təsvir, vergüllə",
                par-tower,ru,Башня,Описание,
                par-tower,en,Tower,Text,
                par-tower,tr,Kule,Metin,
                """);
        writePrices("par-tower,,,1,2,EUR,https://example.com,2026-12-30,confirmed");
    }

    @Test
    void readsValidFiles() throws IOException {
        assertThat(read()).singleElement().satisfies(place -> {
            assertThat(place.getTexts().get("az").description()).isEqualTo("Təsvir, vergüllə");
            assertThat(place.getPrices()).hasSize(1);
        });
    }

    @Test
    void reportsEveryProblemAtOnce() throws IOException {
        write("place_translations.csv", """
                place_id,locale,name,description,note
                par-tower,az,Qala,Təsvir,
                par-tower,en,Tower,,
                """);
        writePrices("""
                par-tower,,,5,2,EUR,https://example.com,2026-12-30,confirmed
                par-tower,,,5,,EUR,https://example.com,2026-12-30,confirmed
                par-tower,,,1,2,EUR,TB/page,2026-12-30,confirmed
                par-tower,2027-02-30,,1,2,EUR,https://example.com,2026-12-30,confirmed
                par-other,,,1,2,EUR,https://example.com,2026-12-30,confirmed""");

        assertThatExceptionOfType(InvalidContentException.class)
                .isThrownBy(this::read)
                .withMessageContaining("place_translations.csv, row 2: description is empty")
                .withMessageContaining("par-tower: no 'ru' translation")
                .withMessageContaining("row 1: min is greater than max")
                .withMessageContaining("row 2: min, max and currency")
                .withMessageContaining("row 3: source_url must be a full link")
                .withMessageContaining("row 4: ")
                .withMessageContaining("unknown place_id par-other");
    }

    @Test
    void rejectsOverlappingPricePeriods() throws IOException {
        writePrices("""
                par-tower,,2027-01-10,1,2,EUR,https://example.com,2026-12-30,confirmed
                par-tower,2027-01-10,,3,3,EUR,https://example.com,2026-12-30,confirmed""");

        assertThatExceptionOfType(InvalidContentException.class)
                .isThrownBy(this::read)
                .withMessageContaining("price periods overlap");
    }

    @Test
    void rejectsTwoCurrenciesForOnePlace() throws IOException {
        writePrices("""
                par-tower,,2027-01-10,1,2,EUR,https://example.com,2026-12-30,confirmed
                par-tower,2027-01-11,,3,3,USD,https://example.com,2026-12-30,confirmed""");

        assertThatExceptionOfType(InvalidContentException.class)
                .isThrownBy(this::read)
                .withMessageContaining("one currency");
    }

    /** Guards the real content once it is in the repository. */
    @Test
    void acceptsTheShippedContent() throws IOException {
        Resource shipped = new ClassPathResource("content/");
        assumeTrue(shipped.createRelative("places.csv").exists(), "no content files yet");
        assertThat(PlaceFileReader.read(shipped)).isNotEmpty();
    }

    private List<Place> read() throws IOException {
        return PlaceFileReader.read(new FileSystemResource(directory + "/"));
    }

    private void writePrices(String rows) throws IOException {
        write("place_prices.csv",
                "place_id,valid_from,valid_to,min,max,currency,source_url,checked_at,status\n" + rows + "\n");
    }

    private void write(String file, String content) throws IOException {
        Files.writeString(directory.resolve(file), content);
    }
}
