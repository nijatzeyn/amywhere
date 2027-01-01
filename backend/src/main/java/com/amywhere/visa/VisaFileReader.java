package com.amywhere.visa;

import static com.amywhere.content.ContentRow.check;

import com.amywhere.common.AppLocale;
import com.amywhere.common.LocalMoney;
import com.amywhere.content.ContentFiles;
import com.amywhere.content.ContentRow;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.core.io.Resource;

/** Reads and checks the two visa files. The columns are described in the README. */
class VisaFileReader {

    static final String RULES = "visa_rules.csv";
    static final String TEXTS = "visa_texts.csv";

    record Key(String citizenship, String countryCode) {
    }

    private final ContentFiles files;
    private final Set<String> knownCountries;
    private final Map<Key, Map<AppLocale, VisaText>> texts = new HashMap<>();
    private final Map<Key, VisaRule> rules = new LinkedHashMap<>();

    private VisaFileReader(Resource directory, Set<String> knownCountries) {
        this.files = new ContentFiles(directory);
        this.knownCountries = knownCountries;
    }

    static Map<Key, VisaRule> read(Resource directory, Set<String> knownCountries) throws IOException {
        VisaFileReader reader = new VisaFileReader(directory, knownCountries);
        reader.files.forEachRow(TEXTS, reader::readText);
        reader.files.forEachRow(RULES, reader::readRule);
        reader.texts.keySet().stream().filter(key -> !reader.rules.containsKey(key))
                .forEach(key -> reader.files.addProblem(TEXTS + ": no rule for " + key));
        reader.files.failOnProblems();
        return Map.copyOf(reader.rules);
    }

    private void readText(ContentRow row) {
        AppLocale locale = AppLocale.fromCode(row.required("locale"));
        String notes = row.optional("notes");
        VisaText text = new VisaText(
                row.optional("type"), row.optional("apply_at"), row.optional("passport_validity"),
                notes == null ? List.of() : List.of(notes.split("\\s*\\|\\s*")));
        check(texts.computeIfAbsent(key(row), key -> new EnumMap<>(AppLocale.class)).put(locale, text) == null,
                "duplicate text");
    }

    private void readRule(ContentRow row) {
        Key key = key(row);
        VisaRule rule = new VisaRule(
                key.citizenship(),
                key.countryCode(),
                row.requiredCode("requirement", VisaRequirement.values(), VisaRequirement::code),
                row.optional("apply_country_code") == null ? null : countryCode(row, "apply_country_code"),
                processingDays(row),
                money(row, "fee"),
                money(row, "service_fee"),
                row.optionalInteger("allowed_stay_days"),
                row.requiredUrl("official_url"),
                row.requiredInteger("cutoff_days"),
                row.requiredInteger("buffer_days"),
                row.optionalInteger("opens_months_before"),
                row.source(),
                openFields(row),
                texts.getOrDefault(key, Map.of()));
        checkConsistency(rule);
        check(rules.put(key, rule) == null, "duplicate rule");
    }

    private void checkConsistency(VisaRule rule) {
        check(knownCountries.contains(rule.countryCode()), "no destination in country " + rule.countryCode());
        check(rule.texts().containsKey(AppLocale.AZ), "no 'az' text");
        check(rule.cutoffDays() <= rule.bufferDays(), "cutoff_days is greater than buffer_days");
        if (rule.requirement() == VisaRequirement.NONE) {
            check(rule.fee() == null && rule.serviceFee() == null && rule.bufferDays() == 0,
                    "a visa-free country has no fees and zero cutoff_days and buffer_days");
        } else {
            // An empty cell must be a known gap, not something the editor forgot.
            check(rule.fee() != null || isMissing(rule, VisaField.FEE), "fee is empty: add fee:missing");
            check(rule.processingDays() != null || isMissing(rule, VisaField.PROCESSING_DAYS),
                    "processing days are empty: add processingDays:missing");
        }
    }

    private static boolean isMissing(VisaRule rule, VisaField field) {
        return rule.fieldStatuses().contains(new FieldStatus(field, FieldStatus.Level.MISSING));
    }

    private static Key key(ContentRow row) {
        return new Key(countryCode(row, "citizenship"), countryCode(row, "country_code"));
    }

    private static String countryCode(ContentRow row, String column) {
        String value = row.required(column);
        check(value.matches("[A-Z]{2}"), column + " must be a 2-letter code");
        return value;
    }

    private static DayRange processingDays(ContentRow row) {
        Integer min = row.optionalInteger("processing_min_days");
        Integer max = row.optionalInteger("processing_max_days");
        check((min == null) == (max == null), "fill both processing days or none");
        check(min == null || min <= max, "processing_min_days is greater than processing_max_days");
        return min == null ? null : new DayRange(min, max);
    }

    private static LocalMoney money(ContentRow row, String name) {
        BigDecimal amount = row.optionalAmount(name + "_amount");
        String currency = row.optionalCurrency(name + "_currency");
        check((amount == null) == (currency == null), name + " needs both an amount and a currency");
        return amount == null ? null : new LocalMoney(amount, currency);
    }

    /** Format: {@code serviceFee:unconfirmed;processingDays:missing}. */
    private static List<FieldStatus> openFields(ContentRow row) {
        String value = row.optional("open_fields");
        if (value == null) {
            return List.of();
        }
        List<FieldStatus> statuses = new ArrayList<>();
        for (String entry : value.split(";")) {
            String[] parts = entry.trim().split(":");
            check(parts.length == 2, "open_fields must look like fee:missing;notes:unconfirmed");
            statuses.add(new FieldStatus(
                    ContentRow.parseCode("open_fields field", parts[0], VisaField.values(), VisaField::code),
                    ContentRow.parseCode("open_fields status", parts[1],
                            FieldStatus.Level.values(), FieldStatus.Level::code)));
        }
        check(statuses.stream().map(FieldStatus::field).distinct().count() == statuses.size(),
                "open_fields names a field twice");
        return List.copyOf(statuses);
    }
}
