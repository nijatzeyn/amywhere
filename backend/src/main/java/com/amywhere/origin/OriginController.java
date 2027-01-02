package com.amywhere.origin;

import com.amywhere.common.AppLocale;
import com.amywhere.flight.FareService;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
class OriginController {

    private static final int MAX_RESULTS = 10;

    private final OriginStore store;
    private final FareService fares;

    OriginController(OriginStore store, FareService fares) {
        this.store = store;
        this.fares = fares;
    }

    /** Without a query it returns the main origins. */
    @GetMapping("/v1/origins")
    List<OriginResponse> search(@RequestParam AppLocale locale, @RequestParam(defaultValue = "") String query) {
        List<OriginCity> cities;
        if (query.isBlank()) {
            cities = store.findByCodes(fares.mainOrigins());
        } else {
            String text = SearchText.simplify(query);
            cities = text.isEmpty() ? List.of() : store.search(text, MAX_RESULTS);
        }
        return cities.stream().map(city -> OriginResponse.from(city, locale)).toList();
    }
}
