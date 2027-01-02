package com.amywhere.localfee;

import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import com.amywhere.content.InvalidContentException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.core.io.FileSystemResource;

class LocalFeeFileReaderTest {

    @TempDir
    private Path directory;

    @Test
    void reportsEveryProblemAtOnce() throws IOException {
        Files.writeString(directory.resolve("local_fees.csv"), """
                fee_id,destination_id,obligation,unit,rate,currency,max_nights,free_below,valid_from,valid_to,source_url,checked_at,status
                a,paris,mandatory,personNight,5,EUR,,,,2027-12-31,https://e.com,2026-12-30,confirmed
                a,paris,mandatory,personNight,6,EUR,,,2027-12-31,,https://e.com,2026-12-30,confirmed
                b,paris,mandatory,personNight,6,,,,,,https://e.com,2026-12-30,confirmed
                c,rome,mandatory,perStay,6,EUR,,,,,https://e.com,2026-12-30,confirmed
                d,rome,mandatory,roomNight,6,EUR,,,2027-02-01,2027-01-01,https://e.com,2026-12-30,confirmed
                a,rome,mandatory,roomNight,6,EUR,,,,,https://e.com,2026-12-30,confirmed
                e,rome,mandatory,lodgingPercent,7.5,,,,,,https://e.com,2026-12-30,confirmed
                """);
        Files.writeString(directory.resolve("local_fee_translations.csv"), "fee_id,locale,name,reason,applies_to\n");

        assertThatExceptionOfType(InvalidContentException.class)
                .isThrownBy(() ->
                        LocalFeeFileReader.read(new FileSystemResource(directory + "/"), Set.of("paris", "rome")))
                .withMessageContaining("row 2: dates overlap")
                .withMessageContaining("row 3: currency is empty")
                .withMessageContaining("row 4: unit must be one of personNight, roomNight, lodgingPercent, oneOff")
                .withMessageContaining("row 5: valid_to is before valid_from")
                .withMessageContaining("row 6: rows of one fee_id must describe one fee")
                .withMessageNotContaining("row 7")
                .withMessageContaining("e: no 'az' translation");
    }
}
