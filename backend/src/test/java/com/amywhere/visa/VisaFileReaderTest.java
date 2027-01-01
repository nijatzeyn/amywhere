package com.amywhere.visa;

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

class VisaFileReaderTest {

    private static final Set<String> COUNTRIES =
            Set.of("GE", "TR", "AE", "UZ", "EG", "CN", "JP", "DE", "FR", "IT", "BE", "HU", "SK");

    @TempDir
    private Path directory;

    @Test
    void reportsEveryProblemAtOnce() throws IOException {
        Files.writeString(directory.resolve("visa_texts.csv"), """
                citizenship,country_code,locale,type,apply_at,passport_validity,notes
                AZ,FR,az,C,,,
                AZ,GE,az,,,,
                AZ,IT,az,,,,
                AZ,XX,az,,,,
                AZ,EG,en,,,,
                AZ,JP,az,,,,
                AZ,CN,az,,,,
                """);
        Files.writeString(directory.resolve("visa_rules.csv"), """
                citizenship,country_code,requirement,apply_country_code,processing_min_days,processing_max_days,\
                fee_amount,fee_currency,service_fee_amount,service_fee_currency,allowed_stay_days,official_url,\
                cutoff_days,buffer_days,opens_months_before,open_fields,source_url,checked_at,status
                AZ,FR,visa,FR,15,45,,,,,90,https://e.com,15,60,6,,https://e.com,2026-12-30,confirmed
                AZ,GE,none,,,,10,USD,,,90,https://e.com,0,0,,,https://e.com,2026-12-30,confirmed
                AZ,IT,visa,IT,15,45,35,EUR,,,90,https://e.com,60,15,6,,https://e.com,2026-12-30,confirmed
                AZ,XX,none,,,,,,,,90,https://e.com,0,0,,,https://e.com,2026-12-30,confirmed
                AZ,EG,none,,,,,,,,90,https://e.com,0,0,,,https://e.com,2026-12-30,confirmed
                AZ,JP,none,,,,,,,,90,https://e.com,0,0,,price:missing,https://e.com,2026-12-30,confirmed
                """);

        assertThatExceptionOfType(InvalidContentException.class)
                .isThrownBy(() -> VisaFileReader.read(new FileSystemResource(directory + "/"), COUNTRIES))
                .withMessageContaining("row 1: fee is empty")
                .withMessageContaining("row 2: a visa-free country has no fees")
                .withMessageContaining("row 3: cutoff_days is greater")
                .withMessageContaining("row 4: no destination in country XX")
                .withMessageContaining("row 5: no 'az' text")
                .withMessageContaining("row 6: open_fields field must be one of fee, serviceFee")
                .withMessageContaining("no rule for Key[citizenship=AZ, countryCode=CN]");
    }

    /** Guards the real content once it is in the repository. */
    @Test
    void acceptsTheShippedContent() throws IOException {
        Resource shipped = new ClassPathResource("content/");
        assumeTrue(shipped.createRelative("visa_rules.csv").exists(), "no visa files yet");
        assertThat(VisaFileReader.read(shipped, COUNTRIES)).isNotEmpty();
    }
}
