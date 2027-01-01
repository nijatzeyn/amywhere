package com.amywhere.content;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.time.DateTimeException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVRecord;
import org.springframework.core.io.Resource;

/**
 * Reads the CSV files of one content directory. Collects every problem before failing, so that an
 * editor can fix them all at once.
 */
public class ContentFiles {

    private static final CSVFormat FORMAT = CSVFormat.RFC4180.builder()
            .setHeader()
            .setSkipHeaderRecord(true)
            .setIgnoreEmptyLines(true)
            .setTrim(true)
            .setNullString("")
            .get();

    private final Resource directory;
    private final List<String> problems = new ArrayList<>();

    public ContentFiles(Resource directory) {
        this.directory = directory;
    }

    public static boolean exists(Resource directory, String file) throws IOException {
        return directory.createRelative(file).exists();
    }

    /** An {@link IllegalArgumentException} from the consumer is recorded as a problem of that row. */
    public void forEachRow(String file, Consumer<ContentRow> consumer) throws IOException {
        try (Reader in = new InputStreamReader(
                        directory.createRelative(file).getInputStream(), StandardCharsets.UTF_8);
                var parser = FORMAT.parse(in)) {
            for (CSVRecord row : parser) {
                try {
                    consumer.accept(new ContentRow(row));
                } catch (IllegalArgumentException | DateTimeException e) {
                    addProblem("%s, row %d: %s".formatted(file, row.getRecordNumber(), e.getMessage()));
                }
            }
        }
    }

    public void addProblem(String problem) {
        problems.add(problem);
    }

    public void failOnProblems() {
        if (!problems.isEmpty()) {
            throw new InvalidContentException(problems);
        }
    }
}
