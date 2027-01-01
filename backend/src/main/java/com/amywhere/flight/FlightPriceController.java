package com.amywhere.flight;

import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.format.annotation.DateTimeFormat.ISO;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
class FlightPriceController {

    private final FlightPriceService service;

    FlightPriceController(FlightPriceService service) {
        this.service = service;
    }

    @GetMapping("/v1/destinations/{id}/flight-price")
    FlightPriceResponse flightPrice(
            @PathVariable String id,
            @RequestParam(defaultValue = "BAK") String origin,
            @RequestParam @DateTimeFormat(iso = ISO.DATE) LocalDate departOn,
            @RequestParam @DateTimeFormat(iso = ISO.DATE) LocalDate returnOn,
            @RequestParam(required = false) String citizenship) {
        return service.getPrice(id, origin, departOn, returnOn, citizenship);
    }
}
