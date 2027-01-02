package com.amywhere.risk;

import com.amywhere.common.AmywhereProperties;
import com.amywhere.common.AppLocale;
import com.amywhere.common.TripDates;
import com.amywhere.content.ContentFiles;
import com.amywhere.destination.DestinationService;
import java.io.IOException;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import org.springframework.stereotype.Service;

/** Risks, kept in memory. Invalid files stop the startup. */
@Service
public class RiskService {

    private static final Logger log = LoggerFactory.getLogger(RiskService.class);

    private final Map<String, List<Risk>> risksByCity;
    private final AmywhereProperties properties;
    private final Clock clock;

    RiskService(
            ResourceLoader resources, AmywhereProperties properties, DestinationService destinations, Clock clock)
            throws IOException {
        Resource directory = resources.getResource(properties.contentLocation());
        List<Risk> risks = List.of();
        if (ContentFiles.exists(directory, RiskFileReader.RISKS)) {
            risks = RiskFileReader.read(directory, destinations.findAllIds());
        } else {
            log.warn("There is no {}", RiskFileReader.RISKS);
        }
        this.risksByCity = risks.stream().collect(Collectors.groupingBy(Risk::destinationId));
        this.properties = properties;
        this.clock = clock;
    }

    /** In file order. Null if nobody has collected the risks of this city yet. */
    public List<RiskResponse> find(String destinationId, TripDates trip, AppLocale locale) {
        List<Risk> risks = risksByCity.get(destinationId);
        if (risks == null) {
            return null;
        }
        LocalDate staleBefore = LocalDate.now(clock).minusDays(properties.contentStaleAfterDays());
        return risks.stream()
                .filter(risk -> !risk.monthsDuring(trip).isEmpty())
                .map(risk -> RiskResponse.from(risk, trip, locale, staleBefore))
                .toList();
    }
}
