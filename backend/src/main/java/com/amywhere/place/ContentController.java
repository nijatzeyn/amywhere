package com.amywhere.place;

import com.amywhere.common.AppLocale;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.format.annotation.DateTimeFormat.ISO;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
class ContentController {

    private final ContentService service;

    ContentController(ContentService service) {
        this.service = service;
    }

    @GetMapping("/v1/destinations/{id}/content")
    ContentResponse content(
            @PathVariable String id,
            @RequestParam @DateTimeFormat(iso = ISO.DATE) LocalDate departOn,
            @RequestParam @DateTimeFormat(iso = ISO.DATE) LocalDate returnOn,
            @RequestParam AppLocale locale) {
        return service.getContent(id, departOn, returnOn, locale);
    }
}
