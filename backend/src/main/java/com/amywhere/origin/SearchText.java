package com.amywhere.origin;

import java.text.Normalizer;
import java.util.Locale;

/** Simplifies names, so that "Bakı", "baki" and "BAKI" are the same. */
final class SearchText {

    private SearchText() {
    }

    /** Lower case, without accents; everything that is not a letter or a digit becomes one space. */
    static String simplify(String text) {
        String lower = text.toLowerCase(Locale.ROOT)
                .replace('ı', 'i')
                .replace('ə', 'e')
                .replace('ø', 'o')
                .replace('ł', 'l')
                .replace('đ', 'd')
                .replace("ß", "ss")
                .replace("æ", "ae");
        return Normalizer.normalize(lower, Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "")
                .replaceAll("[^\\p{L}\\p{N}]+", " ")
                .strip();
    }
}
