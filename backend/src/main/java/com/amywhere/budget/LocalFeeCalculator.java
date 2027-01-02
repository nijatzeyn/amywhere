package com.amywhere.budget;

import com.amywhere.common.Maybe;
import com.amywhere.common.Missing;
import com.amywhere.common.TripDates;
import com.amywhere.exchangerate.AznConverter;
import com.amywhere.localfee.LocalFee;
import com.amywhere.localfee.LocalFee.Unit;
import com.amywhere.localfee.LocalFeeService;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/** Adds up the mandatory local fees of a stay for one adult in one room. */
class LocalFeeCalculator {

    /** Both prices are for one night, in manats, not rounded. */
    record NightPrices(BigDecimal low, BigDecimal high) {
    }

    private LocalFeeCalculator() {
    }

    static CostComponent calculate(
            List<LocalFee> fees, TripDates trip, NightPrices prices, AznConverter converter) {
        if (!LocalFeeService.isTotalKnown(fees, trip)) {
            return CostComponent.missing(CostKind.LOCAL_FEES, Missing.NO_DATA);
        }
        BigDecimal low = BigDecimal.ZERO;
        BigDecimal high = BigDecimal.ZERO;
        for (LocalFee fee : fees) {
            int times = timesCharged(fee, trip);
            if (times > 0) {
                Optional<BigDecimal> forLow = price(fee, prices.low(), converter);
                Optional<BigDecimal> forHigh = price(fee, prices.high(), converter);
                if (forLow.isEmpty() || forHigh.isEmpty()) {
                    return CostComponent.missing(CostKind.LOCAL_FEES, Missing.SOURCE_UNAVAILABLE);
                }
                low = low.add(forLow.get().multiply(BigDecimal.valueOf(times)));
                high = high.add(forHigh.get().multiply(BigDecimal.valueOf(times)));
            }
        }
        return CostComponent.of(
                CostKind.LOCAL_FEES,
                Maybe.of(AznConverter.toWholeManats(low.min(high), low.max(high))),
                fees.stream()
                        .filter(fee -> trip.departOn().datesUntil(trip.returnOn().plusDays(1)).anyMatch(fee::isValidOn))
                        .map(LocalFee::source)
                        .toList(),
                false);
    }

    /** Nights from the first one, so that the night limit counts across a change of the rate. */
    private static int timesCharged(LocalFee fee, TripDates trip) {
        if (fee.unit() == Unit.ONE_OFF) {
            return fee.isValidOn(trip.departOn()) ? 1 : 0;
        }
        int nights = fee.maxNights() == null ? trip.nights() : Math.min(trip.nights(), fee.maxNights());
        LocalDate first = trip.departOn();
        return (int) first.datesUntil(first.plusDays(nights)).filter(fee::isValidOn).count();
    }

    /** Price of one unit; empty if an exchange rate is missing. */
    private static Optional<BigDecimal> price(LocalFee fee, BigDecimal nightPrice, AznConverter converter) {
        if (fee.freeBelow() != null) {
            Optional<BigDecimal> limit = converter.toAzn(fee.freeBelow(), fee.currency());
            if (limit.isEmpty() || nightPrice.compareTo(limit.get()) < 0) {
                return limit.map(ignored -> BigDecimal.ZERO);
            }
        }
        return fee.unit() == Unit.LODGING_PERCENT
                ? Optional.of(nightPrice.multiply(fee.rate()).movePointLeft(2))
                : converter.toAzn(fee.rate(), fee.currency());
    }
}
