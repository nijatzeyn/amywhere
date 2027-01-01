package com.amywhere.budget;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
class BudgetController {

    private final BudgetService service;

    BudgetController(BudgetService service) {
        this.service = service;
    }

    @PostMapping("/v1/budget-estimates")
    BudgetEstimate estimate(@RequestBody BudgetRequest request) {
        return service.estimate(request);
    }
}
