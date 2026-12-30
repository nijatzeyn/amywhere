package com.amywhere.destination;

import com.amywhere.common.AppLocale;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/v1/destinations")
class DestinationController {

    private final DestinationService service;

    DestinationController(DestinationService service) {
        this.service = service;
    }

    @GetMapping
    List<DestinationResponse> list(@RequestParam AppLocale locale) {
        return service.findAll(locale);
    }
}
