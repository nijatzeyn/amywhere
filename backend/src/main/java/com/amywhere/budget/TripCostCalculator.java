package com.amywhere.budget;

import com.amywhere.budget.DailyCost.Level;
import com.amywhere.common.Maybe;
import com.amywhere.common.Missing;
import com.amywhere.common.MoneyRange;
import com.amywhere.common.TripDates;
import com.amywhere.destination.Destination;
import com.amywhere.exchangerate.AznConverter;
import com.amywhere.flight.Fare;
import com.amywhere.localfee.LocalFeeService;
import com.amywhere.visa.VisaService;
import com.amywhere.visa.VisaSummary;
import java.math.BigDecimal;
import java.math.MathContext;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Component;

/** Adds up the costs of a trip for one adult. Every component is rounded to whole manats on its own. */
@Component
class TripCostCalculator {

    private final CostData data;
    private final VisaService visas;
    private final LocalFeeService localFees;
    private final BudgetProperties properties;

    TripCostCalculator(
            CostData data, VisaService visas, LocalFeeService localFees, BudgetProperties properties) {
        this.data = data;
        this.visas = visas;
        this.localFees = localFees;
        this.properties = properties;
    }

    /** {@code cheapStay} plans hostel beds only, so that the high end of lodging drops to the low end. */
    TripCosts calculate(
            Destination destination,
            TripDates trip,
            Maybe<Fare> fare,
            String citizenship,
            boolean cheapStay,
            AznConverter converter) {
        String countryCode = destination.getCountryCode();
        Maybe<VisaSummary> visa = visas.summarize(citizenship, countryCode, trip.departOn(), converter);
        boolean insuranceMandatory = properties.mandatoryInsuranceCountries().contains(countryCode);
        List<DailyCost> daily = data.dailyCostsOf(destination.getId());

        List<CostComponent> components = new ArrayList<>();
        components.add(CostComponent.of(
                CostKind.TICKET, fare.map(f -> MoneyRange.azn(f.priceAzn(), f.priceAzn())), List.of(), false));
        components.add(visa.isPresent()
                ? CostComponent.of(CostKind.VISA, visa.value().cost(), List.of(visa.value().costSource()), false)
                : CostComponent.missing(CostKind.VISA, visa.reason()));
        if (insuranceMandatory) {
            components.add(insurance(countryCode, trip.days(), converter));
        }
        components.add(daily(CostKind.LODGING, daily, trip.nights(), cheapStay, converter));
        components.add(daily(CostKind.FOOD, daily, trip.days(), false, converter));
        components.add(daily(CostKind.TRANSPORT, daily, trip.days(), false, converter));
        components.add(localFees(destination, daily, trip, cheapStay, converter));
        return new TripCosts(destination, trip, fare, visa, insuranceMandatory, components);
    }

    /** Uses the shortest policy that covers the trip; sellers give the range. */
    private CostComponent insurance(String countryCode, int days, AznConverter converter) {
        List<InsurancePrice> longEnough = data.insurancePricesOf(countryCode).stream()
                .filter(price -> price.maxDays() >= days)
                .toList();
        if (longEnough.isEmpty()) {
            return CostComponent.missing(CostKind.INSURANCE, Missing.NO_DATA);
        }
        int shortest = longEnough.stream().mapToInt(InsurancePrice::maxDays).min().orElseThrow();
        List<InsurancePrice> offers = longEnough.stream().filter(price -> price.maxDays() == shortest).toList();
        List<BigDecimal> amounts = offers.stream()
                .map(price -> converter.toAzn(price.amount(), price.currency()))
                .flatMap(Optional::stream)
                .sorted()
                .toList();
        if (amounts.size() < offers.size()) {
            return CostComponent.missing(CostKind.INSURANCE, Missing.SOURCE_UNAVAILABLE);
        }
        return CostComponent.of(
                CostKind.INSURANCE,
                Maybe.of(AznConverter.toWholeManats(amounts.getFirst(), amounts.getLast())),
                offers.stream().map(InsurancePrice::source).toList(),
                false);
    }

    private CostComponent daily(
            CostKind kind, List<DailyCost> costs, int times, boolean lowOnly, AznConverter converter) {
        List<DailyCost> rows = costs.stream()
                .filter(cost -> cost.kind() == kind && (!lowOnly || cost.level() == Level.LOW))
                .toList();
        if (rows.isEmpty()) {
            return CostComponent.missing(kind, Missing.NO_DATA);
        }
        List<BigDecimal> low = amounts(rows, Level.LOW, converter);
        List<BigDecimal> high = lowOnly ? low : amounts(rows, Level.HIGH, converter);
        if (low.size() + (lowOnly ? 0 : high.size()) < rows.size()) {
            return CostComponent.missing(kind, Missing.SOURCE_UNAVAILABLE);   // no exchange rate
        }
        BigDecimal one = averageTimes(low, times);
        BigDecimal other = averageTimes(high, times);
        return CostComponent.of(
                kind,
                Maybe.of(AznConverter.toWholeManats(one.min(other), one.max(other))),
                rows.stream().map(DailyCost::source).toList(),
                differ(low) || differ(high));
    }

    /** Some city taxes are a share of the price of the night, so lodging must be known. */
    private CostComponent localFees(
            Destination destination, List<DailyCost> daily, TripDates trip, boolean cheapStay, AznConverter converter) {
        List<DailyCost> lodging = daily.stream().filter(cost -> cost.kind() == CostKind.LODGING).toList();
        List<BigDecimal> low = amounts(lodging, Level.LOW, converter);
        List<BigDecimal> high = cheapStay ? low : amounts(lodging, Level.HIGH, converter);
        if (low.isEmpty() || high.isEmpty()) {
            return CostComponent.missing(
                    CostKind.LOCAL_FEES, lodging.isEmpty() ? Missing.NO_DATA : Missing.SOURCE_UNAVAILABLE);
        }
        var prices = new LocalFeeCalculator.NightPrices(averageTimes(low, 1), averageTimes(high, 1));
        return LocalFeeCalculator.calculate(
                localFees.mandatoryFeesOf(destination.getId()), trip, prices, converter);
    }

    private static List<BigDecimal> amounts(List<DailyCost> rows, Level level, AznConverter converter) {
        return rows.stream()
                .filter(row -> row.level() == level)
                .map(row -> converter.toAzn(row.amount(), row.currency()))
                .flatMap(Optional::stream)
                .toList();
    }

    /** Divides last, so that a repeating decimal cannot turn 11.50 into 11.49. */
    private static BigDecimal averageTimes(List<BigDecimal> amounts, int times) {
        return amounts.stream()
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .multiply(BigDecimal.valueOf(times))
                .divide(BigDecimal.valueOf(amounts.size()), MathContext.DECIMAL64);
    }

    /** True if the gap between the sources is more than the configured share of the largest one. */
    private boolean differ(List<BigDecimal> amounts) {
        BigDecimal max = amounts.stream().max(Comparator.naturalOrder()).orElseThrow();
        BigDecimal min = amounts.stream().min(Comparator.naturalOrder()).orElseThrow();
        BigDecimal limit = max.multiply(BigDecimal.valueOf(properties.sourcesDifferPercent()));
        return max.subtract(min).multiply(BigDecimal.valueOf(100)).compareTo(limit) > 0;
    }
}
