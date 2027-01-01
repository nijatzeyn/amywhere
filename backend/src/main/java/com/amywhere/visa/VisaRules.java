package com.amywhere.visa;

import com.amywhere.common.AmywhereProperties;
import com.amywhere.content.ContentFiles;
import com.amywhere.destination.Destination;
import com.amywhere.destination.DestinationService;
import java.io.IOException;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import org.springframework.stereotype.Component;

/**
 * All visa rules, kept in memory: there are few of them and they change only with a new version of
 * the application. Invalid files stop the startup.
 */
@Component
class VisaRules {

    private static final Logger log = LoggerFactory.getLogger(VisaRules.class);

    private final Map<VisaFileReader.Key, VisaRule> rules;

    VisaRules(ResourceLoader resources, AmywhereProperties properties, DestinationService destinations)
            throws IOException {
        Resource directory = resources.getResource(properties.contentLocation());
        if (ContentFiles.exists(directory, VisaFileReader.RULES)) {
            this.rules = VisaFileReader.read(directory, destinations.findAll().stream()
                    .map(Destination::getCountryCode).collect(Collectors.toSet()));
            log.info("Loaded {} visa rules", rules.size());
        } else {
            this.rules = Map.of();
            log.warn("No visa files in {}, visa information is unavailable", properties.contentLocation());
        }
    }

    Optional<VisaRule> find(String citizenship, String countryCode) {
        return Optional.ofNullable(rules.get(new VisaFileReader.Key(citizenship, countryCode)));
    }
}
