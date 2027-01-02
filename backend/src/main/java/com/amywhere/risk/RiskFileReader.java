package com.amywhere.risk;

import static com.amywhere.content.ContentRow.check;

import com.amywhere.content.ContentFiles;
import com.amywhere.content.ContentRow;
import com.amywhere.content.Translations;
import java.io.IOException;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.core.io.Resource;

/** Reads and checks the two risk files. The columns are described in the README. */
class RiskFileReader {

    static final String RISKS = "risks.csv";
    static final String TRANSLATIONS = "risk_translations.csv";
    private static final String MONTH = "([1-9]|1[0-2])";

    private RiskFileReader() {
    }

    static List<Risk> read(Resource directory, Set<String> destinationIds) throws IOException {
        ContentFiles files = new ContentFiles(directory);
        Translations<Risk.Text> texts = Translations.read(files, TRANSLATIONS, "risk_id", row ->
                new Risk.Text(row.required("impact"), row.required("advice")));
        Map<String, Risk> risks = new LinkedHashMap<>();
        files.forEachRow(RISKS, row -> {
            Risk risk = risk(row, destinationIds, texts);
            check(risks.put(risk.id(), risk) == null, "duplicate risk_id " + risk.id());
        });
        texts.checkAgainst(risks.keySet(), files);
        files.failOnProblems();
        return List.copyOf(risks.values());
    }

    private static Risk risk(ContentRow row, Set<String> destinationIds, Translations<Risk.Text> texts) {
        String id = row.requiredId("risk_id");
        String months = row.optional("months");
        LocalDate from = row.optionalDate("starts_on");
        LocalDate to = row.optionalDate("ends_on");
        boolean everyYear = months != null && from == null && to == null;
        boolean onePeriod = months == null && from != null && to != null;
        check(everyYear || onePeriod, "fill either months or both starts_on and ends_on");
        check(!everyYear || months.matches(MONTH + "(;" + MONTH + ")*"), "months must look like 7;8");
        check(!onePeriod || !to.isBefore(from), "ends_on is before starts_on");
        return new Risk(
                id,
                row.requiredOneOf("destination_id", destinationIds),
                row.requiredCode("kind", RiskKind.values(), RiskKind::code),
                everyYear
                        ? Arrays.stream(months.split(";")).map(Integer::valueOf).collect(Collectors.toSet())
                        : Set.of(),
                from, to, row.source(), texts.of(id));
    }
}
