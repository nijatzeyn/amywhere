package com.amywhere.content;

import com.amywhere.common.SourceStatus;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.apache.commons.csv.CSVRecord;

/** One CSV row with typed, checked access. Methods throw IllegalArgumentException for bad values. */
public class ContentRow {

    private final CSVRecord row;

    ContentRow(CSVRecord row) {
        this.row = row;
    }

    /** Null if the cell is empty. */
    public String optional(String column) {
        return row.get(column);
    }

    public String required(String column) {
        String value = row.get(column);
        check(value != null, column + " is empty");
        return value;
    }

    public String requiredId(String column) {
        String value = required(column);
        check(value.matches("[a-z0-9]+(-[a-z0-9]+)*"), column + " must look like ist-hagia-sophia");
        return value;
    }

    public String requiredOneOf(String column, Set<String> known) {
        String value = required(column);
        check(known.contains(value), "unknown " + column + " " + value);
        return value;
    }

    public LocalDate optionalDate(String column) {
        String value = row.get(column);
        return value == null ? null : LocalDate.parse(value);
    }

    public BigDecimal optionalAmount(String column) {
        String value = row.get(column);
        check(value == null || value.matches("\\d{1,10}(\\.\\d{1,2})?"),
                column + " must be a number like 12 or 12.50");
        return value == null ? null : new BigDecimal(value);
    }

    public Integer optionalInteger(String column) {
        String value = row.get(column);
        check(value == null || value.matches("\\d{1,5}"), column + " must be a whole number");
        return value == null ? null : Integer.valueOf(value);
    }

    public int requiredInteger(String column) {
        required(column);
        return optionalInteger(column);
    }

    public boolean requiredBoolean(String column) {
        String value = required(column);
        check(value.equals("true") || value.equals("false"), column + " must be true or false");
        return Boolean.parseBoolean(value);
    }

    public String optionalCurrency(String column) {
        String value = row.get(column);
        check(value == null || value.matches("[A-Z]{3}"), column + " must be a 3-letter code");
        return value;
    }

    public String requiredUrl(String column) {
        String value = required(column);
        check(value.startsWith("https://") || value.startsWith("http://"), column + " must be a full link");
        return value;
    }

    public <E> E requiredCode(String column, E[] allowed, Function<E, String> code) {
        return parseCode(column, required(column), allowed, code);
    }

    /** The columns {@code source_url}, {@code checked_at} and {@code status}. */
    public Source source() {
        return new Source(
                requiredUrl("source_url"),
                LocalDate.parse(required("checked_at")),
                requiredCode("status", SourceStatus.values(), SourceStatus::code));
    }

    public static <E> E parseCode(String name, String value, E[] allowed, Function<E, String> code) {
        return Arrays.stream(allowed)
                .filter(candidate -> code.apply(candidate).equals(value))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException(name + " must be one of "
                        + Arrays.stream(allowed).map(code).collect(Collectors.joining(", "))));
    }

    public static void check(boolean valid, String message) {
        if (!valid) {
            throw new IllegalArgumentException(message);
        }
    }
}
