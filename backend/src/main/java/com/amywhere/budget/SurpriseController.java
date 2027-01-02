package com.amywhere.budget;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
class SurpriseController {

    private final SurpriseService service;

    SurpriseController(SurpriseService service) {
        this.service = service;
    }

    @PostMapping("/v1/surprise")
    SurpriseResult surprise(@RequestBody SurpriseRequest request) {
        return service.find(request);
    }
}
