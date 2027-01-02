package com.amywhere.risk;

import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import com.amywhere.content.InvalidContentException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.core.io.FileSystemResource;

class RiskFileReaderTest {

    @TempDir
    private Path directory;

    @Test
    void reportsEveryProblemAtOnce() throws IOException {
        Files.writeString(directory.resolve("risks.csv"), """
                risk_id,destination_id,kind,months,starts_on,ends_on,source_url,checked_at,status
                a,rome,flood,13,,,https://e.com,2026-12-30,confirmed
                b,rome,flood,,,,https://e.com,2026-12-30,confirmed
                c,rome,flood,7,2027-01-01,2027-01-02,https://e.com,2026-12-30,confirmed
                d,rome,storm,7,,,https://e.com,2026-12-30,confirmed
                """);
        Files.writeString(directory.resolve("risk_translations.csv"), "risk_id,locale,impact,advice\n");

        assertThatExceptionOfType(InvalidContentException.class)
                .isThrownBy(() -> RiskFileReader.read(new FileSystemResource(directory + "/"), Set.of("rome")))
                .withMessageContaining("row 1: months must look like 7;8")
                .withMessageContaining("row 2: fill either months or starts_on")
                .withMessageContaining("row 3: fill either months or starts_on")
                .withMessageContaining("row 4: kind must be one of flood");
    }
}
