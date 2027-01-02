package com.amywhere.content;

import com.amywhere.common.AppLocale;
import java.io.IOException;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/** Texts of one translation file by id and language. */
public class Translations<T> {

    private final String file;
    private final Map<String, Map<AppLocale, T>> texts = new HashMap<>();

    private Translations(String file) {
        this.file = file;
    }

    public static <T> Translations<T> read(
            ContentFiles files, String file, String idColumn, Function<ContentRow, T> toText) throws IOException {
        Translations<T> translations = new Translations<>(file);
        files.forEachRow(file, row -> {
            AppLocale locale = AppLocale.fromCode(row.required("locale"));
            Map<AppLocale, T> ofId = translations.texts.computeIfAbsent(
                    row.required(idColumn), id -> new EnumMap<>(AppLocale.class));
            ContentRow.check(ofId.put(locale, toText.apply(row)) == null, "duplicate translation");
        });
        return translations;
    }

    public Map<AppLocale, T> of(String id) {
        return texts.getOrDefault(id, Map.of());
    }

    /** Reports ids without all languages, and texts without a row in the main file. */
    public void checkAgainst(Set<String> ids, ContentFiles files) {
        for (String id : ids) {
            for (AppLocale locale : AppLocale.values()) {
                if (!of(id).containsKey(locale)) {
                    files.addProblem("%s: no '%s' translation".formatted(id, locale.code()));
                }
            }
        }
        texts.keySet().stream().filter(id -> !ids.contains(id))
                .forEach(id -> files.addProblem("%s: unknown id %s".formatted(file, id)));
    }
}
