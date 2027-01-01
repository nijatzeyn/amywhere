package com.amywhere.destination;

import com.amywhere.common.ApiException;
import com.amywhere.common.AppLocale;
import com.amywhere.common.ErrorCode;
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

    /** IATA city code used by the fare source. */
    @Transactional(readOnly = true)
    public String iataOf(String id) {
        return destinations.findById(id)
                .map(Destination::getIata)
                .orElseThrow(() -> ApiException.notFound(ErrorCode.DESTINATION_NOT_FOUND, "Unknown destination"));
    }

    @Transactional(readOnly = true)
    public List<String> allIata() {
        return destinations.findAll().stream().map(Destination::getIata).toList();
    }
}
