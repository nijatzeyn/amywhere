package com.amywhere.origin;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class SearchTextTest {

    @ParameterizedTest
    @CsvSource({
        "Bakı,baki", "BAKI,baki", "Bakü,baku", "İstanbul,istanbul", "Gəncə,gence", "Орёл,орел",
        "Łódź,lodz", "Köln,koln", "Frankfurt-am-Main,frankfurt am main", "'  St. John''s ',st john s", "%_,''"
    })
    void simplifies(String text, String expected) {
        assertThat(SearchText.simplify(text)).isEqualTo(expected);
    }
}
