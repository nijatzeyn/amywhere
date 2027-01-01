package com.amywhere.destination;

import com.amywhere.common.AppLocale;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DestinationService {

    private final DestinationRepository destinations;
    private final DestinationTranslationRepository translations;

    DestinationService(DestinationRepository destinations, DestinationTranslationRepository translations) {
        this.destinations = destinations;
        this.translations = translations;
    }

    @Transactional(readOnly = true)
    public List<DestinationResponse> findAll(AppLocale locale) {
        return translations.findAllByLocale(locale.code()).stream()
                .map(DestinationResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public boolean exists(String id) {
        return destinations.existsById(id);
    }
}
