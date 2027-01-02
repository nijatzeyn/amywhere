package com.amywhere.budget;

import com.amywhere.common.Maybe;
import com.amywhere.common.Missing;
import com.amywhere.common.SourceStatus;
import com.amywhere.common.TripDates;
import com.amywhere.exchangerate.AznConverter;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/** Adds up the mandatory local fees of a stay for one adult in one room. */
@Component
class LocalFeeCalculator {

    /** Both prices are for one night, in manats, not rounded. */
    record NightPrices(BigDecimal low, BigDecimal high) {
    }

    /**
     * Leaves the fees out as a whole if one of them has no reliable amount for one of the nights. A
     * partial sum would look like the full one.
     */
    CostComponent calculate(List<LocalFee> fees, TripDates trip, NightPrices prices, AznConverter converter) {
        if (fees.isEmpty()) {
            return CostComponent.missing(CostKind.LOCAL_FEES, Missing.NO_DATA);
        }
        BigDecimal low = BigDecimal.ZERO;
        BigDecimal high = BigDecimal.ZERO;
        Set<LocalFee> used = new LinkedHashSet<>();
        Map<String, List<LocalFee>> byName = fees.stream().collect(Collectors.groupingBy(LocalFee::name));
        for (int night = 0; night < trip.nights(); night++) {
            LocalDate date = trip.departOn().plusDays(night);
            for (List<LocalFee> versions : byName.values()) {
                LocalFee fee = versions.stream().filter(version -> version.isValidOn(date)).findFirst().orElse(null);
                if (fee == null || fee.rate() == null || fee.source().status() == SourceStatus.CONFLICTING) {
                    return CostComponent.missing(CostKind.LOCAL_FEES, Missing.NO_DATA);
                }
                used.add(fee);
                if (fee.maxNights() != null && night >= fee.maxNights()) {
                    continue;
                }
                Optional<BigDecimal> forLow = perNight(fee, prices.low(), converter);
                Optional<BigDecimal> forHigh = perNight(fee, prices.high(), converter);
                if (forLow.isEmpty() || forHigh.isEmpty()) {
                    return CostComponent.missing(CostKind.LOCAL_FEES, Missing.SOURCE_UNAVAILABLE);
                }
                low = low.add(forLow.get());
                high = high.add(forHigh.get());
            }
        }
        return CostComponent.of(
                CostKind.LOCAL_FEES,
                Maybe.of(AznConverter.toWholeManats(low.min(high), low.max(high))),
                used.stream().map(LocalFee::source).toList(),
                false);
    }

    /** Empty if an exchange rate is missing. */
    private static Optional<BigDecimal> perNight(LocalFee fee, BigDecimal nightPrice, AznConverter converter) {
        if (fee.freeBelow() != null) {
            Optional<BigDecimal> limit = converter.toAzn(fee.freeBelow(), fee.currency());
            if (limit.isEmpty() || nightPrice.compareTo(limit.get()) < 0) {
                return limit.map(ignored -> BigDecimal.ZERO);
            }
        }
        return fee.unit() == LocalFee.Unit.LODGING_PERCENT
                ? Optional.of(nightPrice.multiply(fee.rate()).movePointLeft(2))
                : converter.toAzn(fee.rate(), fee.currency());
    }
}
