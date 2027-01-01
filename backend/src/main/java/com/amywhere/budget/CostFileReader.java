package com.amywhere.budget;

import static com.amywhere.content.ContentRow.check;

import com.amywhere.budget.DailyCost.Level;
import com.amywhere.content.ContentFiles;
import com.amywhere.content.ContentRow;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.core.io.Resource;

/** Reads and checks the two cost files. The columns are described in the README. */
class CostFileReader {

    static final String DAILY_COSTS = "daily_costs.csv";
    static final String INSURANCE_PRICES = "insurance_prices.csv";
    static final List<CostKind> DAILY_KINDS = List.of(CostKind.LODGING, CostKind.FOOD, CostKind.TRANSPORT);

    private CostFileReader() {
    }

    static Map<String, List<DailyCost>> readDailyCosts(Resource directory, Set<String> destinationIds)
            throws IOException {
        ContentFiles files = new ContentFiles(directory);
        Map<String, List<DailyCost>> costs = new LinkedHashMap<>();
        files.forEachRow(DAILY_COSTS, row -> {
            String destinationId = row.required("destination_id");
            check(destinationIds.contains(destinationId), "unknown destination_id " + destinationId);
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
