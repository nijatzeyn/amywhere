package com.amywhere.budget;

import com.amywhere.common.AmywhereProperties;
import com.amywhere.content.ContentFiles;
import com.amywhere.destination.Destination;
import com.amywhere.destination.DestinationService;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import org.springframework.stereotype.Component;

/** Daily costs, insurance prices and local fees, kept in memory. Invalid files stop the startup. */
@Component
class CostData {

    private static final Logger log = LoggerFactory.getLogger(CostData.class);

    private final Map<String, List<DailyCost>> dailyCosts;
    private final Map<String, List<InsurancePrice>> insurancePrices;
    private final Map<String, List<LocalFee>> localFees;

    CostData(ResourceLoader resources, AmywhereProperties properties, DestinationService destinations)
            throws IOException {
        Resource directory = resources.getResource(properties.contentLocation());
        Set<String> destinationIds =
                destinations.findAll().stream().map(Destination::getId).collect(Collectors.toSet());
        this.dailyCosts = exists(directory, CostFileReader.DAILY_COSTS)
                ? CostFileReader.readDailyCosts(directory, destinationIds)
                : Map.of();
        this.insurancePrices = exists(directory, CostFileReader.INSURANCE_PRICES)
                ? CostFileReader.readInsurancePrices(directory)
                : Map.of();
        this.localFees = exists(directory, CostFileReader.LOCAL_FEES)
                ? CostFileReader.readLocalFees(directory, destinationIds)
                : Map.of();
    }

    /** Empty if nobody has collected the costs of this city yet. */
    List<DailyCost> dailyCostsOf(String destinationId) {
        return dailyCosts.getOrDefault(destinationId, List.of());
    }

    List<InsurancePrice> insurancePricesOf(String countryCode) {
        return insurancePrices.getOrDefault(countryCode, List.of());
    }

    /** Empty if it is unknown whether the city has such fees. */
    List<LocalFee> localFeesOf(String destinationId) {
        return localFees.getOrDefault(destinationId, List.of());
    }

    private static boolean exists(Resource directory, String file) throws IOException {
        boolean exists = ContentFiles.exists(directory, file);
        if (!exists) {
            log.warn("There is no {}, trip totals are incomplete", file);
        }
        return exists;
    }
}
