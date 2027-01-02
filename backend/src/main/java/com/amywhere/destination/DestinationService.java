package com.amywhere.destination;

import com.amywhere.common.ApiException;
import com.amywhere.common.AppLocale;
import com.amywhere.common.ErrorCode;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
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
    public Destination get(String id) {
        return destinations.findById(id)
                .orElseThrow(() -> ApiException.notFound(ErrorCode.DESTINATION_NOT_FOUND, "Unknown destination"));
    }

    @Transactional(readOnly = true)
    public List<Destination> findAll() {
        return destinations.findAll();
    }

    public Set<String> findAllIds() {
        return findAll().stream().map(Destination::getId).collect(Collectors.toSet());
    }
}
