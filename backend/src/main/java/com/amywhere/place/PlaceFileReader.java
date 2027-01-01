package com.amywhere.place;

import com.amywhere.common.AppLocale;
import com.amywhere.common.SourceStatus;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVRecord;
import org.springframework.core.io.Resource;

/**
 * Reads and checks the three place files. Collects every problem before failing, so that an editor
 * can fix them all at once. The columns are described in the README.
 */
class PlaceFileReader {

    static final String PLACES = "places.csv";
    static final String TRANSLATIONS = "place_translations.csv";
    static final String PRICES = "place_prices.csv";

    private static final CSVFormat FORMAT = CSVFormat.RFC4180.builder()
            .setHeader()
            .setSkipHeaderRecord(true)
            .setIgnoreEmptyLines(true)
            .setTrim(true)
            .setNullString("")
            .get();

    private final List<String> problems = new ArrayList<>();
    private final Map<String, Map<String, PlaceText>> texts = new HashMap<>();
    private final Map<String, List<PlacePrice>> prices = new HashMap<>();
    private final Map<String, Place> places = new LinkedHashMap<>();

    private PlaceFileReader() {
    }

    static List<Place> read(Resource directory) throws IOException {
        PlaceFileReader reader = new PlaceFileReader();
        reader.forEachRow(directory, TRANSLATIONS, reader::readTranslation);
        reader.forEachRow(directory, PRICES, reader::readPrice);
        reader.forEachRow(directory, PLACES, reader::readPlace);
        reader.checkReferences();
        if (!reader.problems.isEmpty()) {
            throw new InvalidContentException(reader.problems);
        }
        return List.copyOf(reader.places.values());
    }

    private void forEachRow(Resource directory, String file, Consumer<CSVRecord> consumer) throws IOException {
        try (Reader in = new InputStreamReader(
                        directory.createRelative(file).getInputStream(), StandardCharsets.UTF_8);
                var parser = FORMAT.parse(in)) {
            for (CSVRecord row : parser) {
                try {
                    consumer.accept(row);
                } catch (IllegalArgumentException | DateTimeException e) {
                    problems.add("%s, row %d: %s".formatted(file, row.getRecordNumber(), e.getMessage()));
                }
            }
        }
    }

    private void readTranslation(CSVRecord row) {
        String locale = AppLocale.fromCode(required(row, "locale")).code();
        PlaceText text = new PlaceText(required(row, "name"), required(row, "description"), row.get("note"));
        check(texts.computeIfAbsent(required(row, "place_id"), id -> new HashMap<>()).put(locale, text) == null,
                "duplicate translation");
    }

    private void readPrice(CSVRecord row) {
        LocalDate from = optionalDate(row, "valid_from");
        LocalDate to = optionalDate(row, "valid_to");
        check(from == null || to == null || !from.isAfter(to), "valid_from is after valid_to");

        BigDecimal min = optionalAmount(row, "min");
        BigDecimal max = optionalAmount(row, "max");
        String currency = row.get("currency");
        boolean known = min != null;
        check(known == (max != null) && known == (currency != null),
                "min, max and currency must be all filled or all empty");
        if (known) {
            check(min.signum() >= 0 && min.compareTo(max) <= 0, "expected 0 <= min <= max");
            check(currency.matches("[A-Z]{3}"), "currency must be a 3-letter code");
        }
        prices.computeIfAbsent(required(row, "place_id"), id -> new ArrayList<>())
                .add(new PlacePrice(from, to, min, max, currency, source(row)));
    }

    private void readPlace(CSVRecord row) {
        String id = required(row, "place_id");
        check(id.matches("[a-z0-9]+(-[a-z0-9]+)*"), "place_id must look like ist-hagia-sophia");
        Place place = new Place(
                id,
                required(row, "destination_id"),
                kind(required(row, "kind")),
                places.size(),
                required(row, "map_query"),
                bool(required(row, "check_before_visit")),
                source(row),
                texts.getOrDefault(id, Map.of()),
                prices.getOrDefault(id, List.of()));
        check(places.put(id, place) == null, "duplicate place_id " + id);
    }

    private void checkReferences() {
        for (Place place : places.values()) {
            for (AppLocale locale : AppLocale.values()) {
                if (!place.getTexts().containsKey(locale.code())) {
                    problems.add("%s: no '%s' translation".formatted(place.getId(), locale.code()));
                }
            }
            checkPeriods(place);
            if (place.getPrices().stream().filter(PlacePrice::isKnown).map(PlacePrice::currency).distinct().count() > 1) {
                problems.add(place.getId() + ": all prices must use one currency");
            }
        }
        texts.keySet().stream().filter(id -> !places.containsKey(id))
                .forEach(id -> problems.add(TRANSLATIONS + ": unknown place_id " + id));
        prices.keySet().stream().filter(id -> !places.containsKey(id))
                .forEach(id -> problems.add(PRICES + ": unknown place_id " + id));
    }

    private void checkPeriods(Place place) {
        List<PlacePrice> sorted = place.getPrices().stream()
                .sorted(Comparator.comparing(PlacePrice::firstDay))
                .toList();
        for (int i = 1; i < sorted.size(); i++) {
            if (!sorted.get(i).firstDay().isAfter(sorted.get(i - 1).lastDay())) {
                problems.add(place.getId() + ": price periods overlap");
                return;
            }
        }
    }

    private static Source source(CSVRecord row) {
        String url = required(row, "source_url");
        check(url.startsWith("https://") || url.startsWith("http://"), "source_url must be a full link");
        return new Source(
                url, LocalDate.parse(required(row, "checked_at")), status(required(row, "status")));
    }

    private static PlaceKind kind(String code) {
        for (PlaceKind kind : PlaceKind.values()) {
            if (kind.code().equals(code)) {
                return kind;
            }
        }
        throw new IllegalArgumentException("kind must be famous or hiddenGem");
    }

    private static SourceStatus status(String code) {
        for (SourceStatus status : SourceStatus.values()) {
            if (status.code().equals(code)) {
                return status;
            }
        }
        throw new IllegalArgumentException("status must be confirmed, unconfirmed or conflicting");
    }

    private static boolean bool(String value) {
        check(value.equals("true") || value.equals("false"), "check_before_visit must be true or false");
        return Boolean.parseBoolean(value);
    }

    private static LocalDate optionalDate(CSVRecord row, String column) {
        String value = row.get(column);
        return value == null ? null : LocalDate.parse(value);
    }

    private static BigDecimal optionalAmount(CSVRecord row, String column) {
        String value = row.get(column);
        if (value == null) {
            return null;
        }
        check(value.matches("\\d{1,10}(\\.\\d{1,2})?"), column + " must be a number like 12 or 12.50");
        return new BigDecimal(value);
    }

    private static String required(CSVRecord row, String column) {
        String value = row.get(column);
        check(value != null, column + " is empty");
        return value;
    }

    private static void check(boolean valid, String message) {
        if (!valid) {
            throw new IllegalArgumentException(message);
        }
    }
}
