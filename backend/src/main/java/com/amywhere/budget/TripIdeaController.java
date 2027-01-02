package com.amywhere.budget;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
class TripIdeaController {

    private final TripIdeaService service;

    TripIdeaController(TripIdeaService service) {
        this.service = service;
    }

    @GetMapping("/v1/trip-ideas")
    TripIdeasResponse tripIdeas(
            @RequestParam(defaultValue = "BAK") String origin, @RequestParam(required = false) String citizenship) {
        return service.find(origin, citizenship);
    }
}
