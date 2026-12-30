package com.amywhere.common;

import org.springframework.core.convert.converter.Converter;
import org.springframework.stereotype.Component;

/** Lets controllers take {@code ?locale=az} directly as an {@link AppLocale}. */
@Component
public class AppLocaleConverter implements Converter<String, AppLocale> {

    @Override
    public AppLocale convert(String source) {
        return AppLocale.fromCode(source);
    }
}
