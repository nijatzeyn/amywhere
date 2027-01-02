package com.amywhere.origin;

import com.amywhere.common.AppLocale;
import java.util.Locale;

/** {@code nameLocale} is {@code en} if the city name is not translated. */
public record OriginResponse(String iata, String city, String countryCode, String country, AppLocale nameLocale) {

    static OriginResponse from(OriginCity city, AppLocale locale) {
        String name = city.names().get(locale);
        boolean translated = !name.equals(city.names().get(AppLocale.EN));
        return new OriginResponse(
                city.iata(), name, city.countryCode(),
                Locale.of("", city.countryCode()).getDisplayCountry(Locale.of(locale.code())),
                translated ? locale : AppLocale.EN);
    }
}
