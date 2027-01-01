package com.amywhere.place;

import static com.amywhere.content.ContentRow.check;

import com.amywhere.common.AppLocale;
import com.amywhere.content.ContentFiles;
import com.amywhere.content.ContentRow;
import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.core.io.Resource;

/** Reads and checks the three place files. The columns are described in the README. */
class PlaceFileReader {

    static final String PLACES = "places.csv";
    static final String TRANSLATIONS = "place_translations.csv";
    static final String PRICES = "place_prices.csv";

    private final ContentFiles files;
    private final Map<String, Map<String, PlaceText>> texts = new HashMap<>();
    private final Map<String, List<PlacePrice>> prices = new HashMap<>();
    private final Map<String, Place> places = new LinkedHashMap<>();

    private PlaceFileReader(Resource directory) {
        this.files = new ContentFiles(directory);
    }

    static List<Place> read(Resource directory) throws IOException {
        PlaceFileReader reader = new PlaceFileReader(directory);
        reader.files.forEachRow(TRANSLATIONS, reader::readTranslation);
        reader.files.forEachRow(PRICES, reader::readPrice);
        reader.files.forEachRow(PLACES, reader::readPlace);
        reader.checkReferences();
        reader.files.failOnProblems();
        return List.copyOf(reader.places.values());
    }

    private void readTranslation(ContentRow row) {
        String locale = AppLocale.fromCode(row.required("locale")).code();
        PlaceText text = new PlaceText(row.required("name"), row.required("description"), row.optional("note"));
        check(texts.computeIfAbsent(row.required("place_id"), id -> new HashMap<>()).put(locale, text) == null,
                "duplicate translation");
    }

    private void readPrice(ContentRow row) {
        LocalDate from = row.optionalDate("valid_from");
        LocalDate to = row.optionalDate("valid_to");
        check(from == null || to == null || !from.isAfter(to), "valid_from is after valid_to");

        BigDecimal min = row.optionalAmount("min");
        BigDecimal max = row.optionalAmount("max");
        String currency = row.optionalCurrency("currency");
        boolean known = min != null;
        check(known == (max != null) && known == (currency != null),
                "min, max and currency must be all filled or all empty");
        check(!known || min.compareTo(max) <= 0, "min is greater than max");
        prices.computeIfAbsent(row.required("place_id"), id -> new ArrayList<>())
                .add(new PlacePrice(from, to, min, max, currency, row.source()));
    }

    private void readPlace(ContentRow row) {
        String id = row.required("place_id");
        check(id.matches("[a-z0-9]+(-[a-z0-9]+)*"), "place_id must look like ist-hagia-sophia");
        Place place = new Place(
                id,
                row.required("destination_id"),
                row.requiredCode("kind", PlaceKind.values(), PlaceKind::code),
                places.size(),
                row.required("map_query"),
                row.requiredBoolean("check_before_visit"),
                row.source(),
                texts.getOrDefault(id, Map.of()),
                prices.getOrDefault(id, List.of()));
        check(places.put(id, place) == null, "duplicate place_id " + id);
    }

    private void checkReferences() {
        for (Place place : places.values()) {
            for (AppLocale locale : AppLocale.values()) {
                if (!place.getTexts().containsKey(locale.code())) {
                    files.addProblem("%s: no '%s' translation".formatted(place.getId(), locale.code()));
                }
            }
            checkPrices(place);
        }
        texts.keySet().stream().filter(id -> !places.containsKey(id))
                .forEach(id -> files.addProblem(TRANSLATIONS + ": unknown place_id " + id));
        prices.keySet().stream().filter(id -> !places.containsKey(id))
                .forEach(id -> files.addProblem(PRICES + ": unknown place_id " + id));
    }

    private void checkPrices(Place place) {
        List<PlacePrice> sorted = place.getPrices().stream()
                .sorted(Comparator.comparing(PlacePrice::firstDay))
                .toList();
        if (sorted.stream().filter(PlacePrice::isKnown).map(PlacePrice::currency).distinct().count() > 1) {
            files.addProblem(place.getId() + ": all prices must use one currency");
        }
        for (int i = 1; i < sorted.size(); i++) {
            if (!sorted.get(i).firstDay().isAfter(sorted.get(i - 1).lastDay())) {
                files.addProblem(place.getId() + ": price periods overlap");
                return;
            }
        }
    }
}
