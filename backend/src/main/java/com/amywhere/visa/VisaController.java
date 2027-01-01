package com.amywhere.visa;

import com.amywhere.common.AppLocale;
import com.amywhere.common.Maybe;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.format.annotation.DateTimeFormat.ISO;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
class VisaController {

    private final VisaService service;

    VisaController(VisaService service) {
        this.service = service;
    }

    @GetMapping("/v1/destinations/{id}/visa")
    Maybe<VisaResponse> visa(
            @PathVariable String id,
            @RequestParam(required = false) String citizenship,
            @RequestParam @DateTimeFormat(iso = ISO.DATE) LocalDate departOn,
            @RequestParam AppLocale locale) {
        return service.getVisa(id, citizenship, departOn, locale);
    }
}
