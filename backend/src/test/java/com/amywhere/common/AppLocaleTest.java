package com.amywhere.common;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

class AppLocaleTest {

    @ParameterizedTest
    @EnumSource
    void parsesItsOwnCode(AppLocale locale) {
        assertThat(AppLocale.fromCode(locale.code())).isEqualTo(locale);
    }

    @ParameterizedTest
    @ValueSource(strings = {"de", "AZ", ""})
    void rejectsUnknownCode(String code) {
        assertThatIllegalArgumentException().isThrownBy(() -> AppLocale.fromCode(code));
    }

    @Test
    void doesNotEchoTheSubmittedValue() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> AppLocale.fromCode("secret"))
                .withMessageNotContaining("secret");
    }
}
