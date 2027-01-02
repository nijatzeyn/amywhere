package com.amywhere.budget;

import static com.amywhere.content.ContentRow.check;

import com.amywhere.budget.DailyCost.Level;
import com.amywhere.content.ContentFiles;
import com.amywhere.content.ContentRow;
import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.core.io.Resource;

/** Reads and checks the three cost files. The columns are described in the README. */
class CostFileReader {

    static final String DAILY_COSTS = "daily_costs.csv";
    static final String INSURANCE_PRICES = "insurance_prices.csv";
    static final String LOCAL_FEES = "local_fees.csv";
    static final List<CostKind> DAILY_KINDS = List.of(CostKind.LODGING, CostKind.FOOD, CostKind.TRANSPORT);

    private CostFileReader() {
    }

    static Map<String, List<DailyCost>> readDailyCosts(Resource directory, Set<String> destinationIds)
            throws IOException {
        ContentFiles files = new ContentFiles(directory);
        Map<String, List<DailyCost>> costs = new LinkedHashMap<>();
        files.forEachRow(DAILY_COSTS, row -> {
            String destinationId = destinationId(row, destinationIds);
            costs.computeIfAbsent(destinationId, id -> new ArrayList<>()).add(new DailyCost(
                    row.requiredCode("kind", DAILY_KINDS.toArray(CostKind[]::new), CostKind::code),
                    row.requiredCode("level", Level.values(), Level::code),
                    amount(row), currency(row), row.source()));
        });
        costs.forEach((id, rows) -> checkComplete(id, rows, files));
        files.failOnProblems();
        return Map.copyOf(costs);
    }

    static Map<String, List<InsurancePrice>> readInsurancePrices(Resource directory) throws IOException {
        ContentFiles files = new ContentFiles(directory);
        Map<String, List<InsurancePrice>> prices = new LinkedHashMap<>();
        files.forEachRow(INSURANCE_PRICES, row -> {
            String countryCode = row.required("country_code");
            check(countryCode.matches("[A-Z]{2}"), "country_code must be a 2-letter code");
            prices.computeIfAbsent(countryCode, code -> new ArrayList<>()).add(new InsurancePrice(
                    row.requiredInteger("max_days"), amount(row), currency(row), row.source()));
        });
        files.failOnProblems();
        return Map.copyOf(prices);
    }

    static Map<String, List<LocalFee>> readLocalFees(Resource directory, Set<String> destinationIds)
            throws IOException {
        ContentFiles files = new ContentFiles(directory);
        Map<String, List<LocalFee>> fees = new LinkedHashMap<>();
        files.forEachRow(LOCAL_FEES, row -> {
            List<LocalFee> ofCity =
                    fees.computeIfAbsent(destinationId(row, destinationIds), id -> new ArrayList<>());
            LocalFee fee = localFee(row);
            check(ofCity.stream().noneMatch(other -> other.name().equals(fee.name()) && other.overlaps(fee)),
                    "dates overlap with another row of the same fee");
            ofCity.add(fee);
        });
        files.failOnProblems();
        return Map.copyOf(fees);
    }

    private static LocalFee localFee(ContentRow row) {
        LocalFee.Unit unit = row.requiredCode("unit", LocalFee.Unit.values(), LocalFee.Unit::code);
        BigDecimal rate = row.optionalAmount("rate");
        BigDecimal freeBelow = row.optionalAmount("free_below");
        String currency = row.optionalCurrency("currency");
        boolean isMoney = unit != LocalFee.Unit.LODGING_PERCENT;
        check(currency != null || !(isMoney && rate != null || freeBelow != null), "currency is empty");
        LocalDate from = row.optionalDate("valid_from");
        LocalDate to = row.optionalDate("valid_to");
        check(from == null || to == null || !to.isBefore(from), "valid_to is before valid_from");
        return new LocalFee(
                row.required("name"), unit, rate, currency, row.optionalInteger("max_nights"), freeBelow,
                from, to, row.source());
    }

    private static String destinationId(ContentRow row, Set<String> known) {
        String id = row.required("destination_id");
        check(known.contains(id), "unknown destination_id " + id);
        return id;
    }

    /** A forgotten row would silently make a city look cheaper. */
    private static void checkComplete(String id, List<DailyCost> rows, ContentFiles files) {
        for (CostKind kind : DAILY_KINDS) {
            for (Level level : Level.values()) {
                if (rows.stream().noneMatch(row -> row.kind() == kind && row.level() == level)) {
                    files.addProblem("%s: no %s %s cost".formatted(id, level.code(), kind.code()));
                }
            }
        }
    }

    private static BigDecimal amount(ContentRow row) {
        row.required("amount");
        return row.optionalAmount("amount");
    }

    private static String currency(ContentRow row) {
        row.required("currency");
        return row.optionalCurrency("currency");
    }
}
