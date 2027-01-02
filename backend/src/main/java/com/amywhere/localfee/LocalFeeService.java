package com.amywhere.localfee;

import com.amywhere.common.AmywhereProperties;
import com.amywhere.common.AppLocale;
import com.amywhere.common.TripDates;
import com.amywhere.content.ContentFiles;
import com.amywhere.destination.DestinationService;
import com.amywhere.exchangerate.AznConverter;
import com.amywhere.localfee.LocalFee.Obligation;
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

/** Local fees, kept in memory. Invalid files stop the startup. */
@Service
public class LocalFeeService {

    private static final Logger log = LoggerFactory.getLogger(LocalFeeService.class);

    private final Map<String, List<LocalFee>> feesByCity;
    private final AmywhereProperties properties;
    private final Clock clock;

    LocalFeeService(
            ResourceLoader resources, AmywhereProperties properties, DestinationService destinations, Clock clock)
            throws IOException {
        Resource directory = resources.getResource(properties.contentLocation());
        List<LocalFee> fees = List.of();
        if (ContentFiles.exists(directory, LocalFeeFileReader.LOCAL_FEES)) {
            fees = LocalFeeFileReader.read(directory, destinations.findAllIds());
        } else {
            log.warn("There is no {}, trip totals are incomplete", LocalFeeFileReader.LOCAL_FEES);
        }
        this.feesByCity = fees.stream().collect(Collectors.groupingBy(LocalFee::destinationId));
        this.properties = properties;
        this.clock = clock;
    }

    /** Empty if it is unknown whether the city has such fees. */
    public List<LocalFee> mandatoryFeesOf(String destinationId) {
        return feesByCity.getOrDefault(destinationId, List.of()).stream()
                .filter(fee -> fee.obligation() == Obligation.MANDATORY)
                .toList();
    }

    /** Fees valid during the trip. Null if nobody has collected the fees of this city yet. */
    public List<LocalFeeResponse> find(
            String destinationId, TripDates trip, AppLocale locale, AznConverter converter) {
        List<LocalFee> fees = feesByCity.get(destinationId);
        if (fees == null) {
            return null;
        }
        boolean totalIsKnown = isTotalKnown(mandatoryFeesOf(destinationId), trip);
        LocalDate staleBefore = LocalDate.now(clock).minusDays(properties.contentStaleAfterDays());
        return fees.stream()
                .filter(fee -> trip.departOn().datesUntil(trip.returnOn().plusDays(1)).anyMatch(fee::isValidOn))
                .map(fee -> LocalFeeResponse.from(
                        fee, totalIsKnown && fee.obligation() == Obligation.MANDATORY, locale, converter, staleBefore))
                .toList();
    }

    /**
     * True if every fee has a reliable rate for every night. Otherwise fees are left out of the total as
     * a whole, because a partial sum would look like the full one.
     */
    public static boolean isTotalKnown(List<LocalFee> mandatoryFees, TripDates trip) {
        Map<String, List<LocalFee>> byId = mandatoryFees.stream().collect(Collectors.groupingBy(LocalFee::id));
        int chargedDays = Math.max(1, trip.nights());   // a day trip can still have a one-off fee
        return !byId.isEmpty() && byId.values().stream().allMatch(versions ->
                trip.departOn().datesUntil(trip.departOn().plusDays(chargedDays)).allMatch(day ->
                        versions.stream().anyMatch(fee -> fee.isValidOn(day) && fee.hasReliableRate())));
    }
}
