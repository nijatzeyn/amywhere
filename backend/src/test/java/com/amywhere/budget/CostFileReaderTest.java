package com.amywhere.budget;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import com.amywhere.content.InvalidContentException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;

class CostFileReaderTest {

    private static final Set<String> CITIES = Set.of(
            "tbilisi", "istanbul", "dubai", "tashkent", "cairo", "beijing", "tokyo", "berlin", "paris", "venice",
            "rome", "brussels", "budapest", "bratislava");

    @TempDir
    private Path directory;

    @Test
    void reportsEveryProblemAtOnce() throws IOException {
        Files.writeString(directory.resolve("daily_costs.csv"), """
                destination_id,kind,level,amount,currency,source_url,checked_at,status
                paris,lodging,low,20,EUR,https://e.com,2026-12-30,unconfirmed
                atlantis,food,low,20,EUR,https://e.com,2026-12-30,unconfirmed
                paris,visa,low,20,EUR,https://e.com,2026-12-30,unconfirmed
                paris,food,low,,EUR,https://e.com,2026-12-30,unconfirmed
                paris,food,low,20,EUR,,2026-12-30,unconfirmed
                """);

        assertThatExceptionOfType(InvalidContentException.class)
                .isThrownBy(() -> CostFileReader.readDailyCosts(new FileSystemResource(directory + "/"), CITIES))
                .withMessageContaining("row 2: unknown destination_id atlantis")
                .withMessageContaining("row 3: kind must be one of lodging, food, transport")
                .withMessageContaining("row 4: amount is empty")
                .withMessageContaining("row 5: source_url is empty")
                .withMessageContaining("paris: no high lodging cost");
    }

    /** Guards the real content once it is in the repository. */
    @Test
    void acceptsTheShippedContent() throws IOException {
        Resource shipped = new ClassPathResource("content/");
        assumeTrue(shipped.createRelative("daily_costs.csv").exists(), "no cost files yet");
        assertThat(CostFileReader.readDailyCosts(shipped, CITIES)).hasSize(14);
        assertThat(CostFileReader.readInsurancePrices(shipped)).isNotEmpty();
    }
}
