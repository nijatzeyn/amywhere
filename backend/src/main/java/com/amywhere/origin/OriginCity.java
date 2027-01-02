package com.amywhere.origin;

import com.amywhere.common.AppLocale;
import java.util.Map;

/** @param names one name per language; the English one where there is no translation */
record OriginCity(String iata, String countryCode, Map<AppLocale, String> names, int airportCount) {
}
