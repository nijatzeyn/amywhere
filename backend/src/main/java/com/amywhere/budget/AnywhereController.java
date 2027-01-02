package com.amywhere.budget;

import java.time.LocalDate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
class AnywhereController {

    private final AnywhereService service;

    AnywhereController(AnywhereService service) {
        this.service = service;
    }

    @GetMapping("/v1/anywhere")
    AnywhereResult anywhere(
            @RequestParam(defaultValue = BudgetService.DEFAULT_ORIGIN) String origin,
            @RequestParam LocalDate departOn,
            @RequestParam LocalDate returnOn,
            @RequestParam(required = false) String citizenship) {
        return service.find(origin, departOn, returnOn, citizenship);
    }
}
