package com.amywhere.localfee;

import static com.amywhere.content.ContentRow.check;

import com.amywhere.content.ContentFiles;
import com.amywhere.content.ContentRow;
import com.amywhere.content.Translations;
import com.amywhere.localfee.LocalFee.Obligation;
import com.amywhere.localfee.LocalFee.Unit;
import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.core.io.Resource;

/** Reads and checks the two files of local fees. The columns are described in the README. */
class LocalFeeFileReader {

    static final String LOCAL_FEES = "local_fees.csv";
    static final String TRANSLATIONS = "local_fee_translations.csv";

    private LocalFeeFileReader() {
    }

    static List<LocalFee> read(Resource directory, Set<String> destinationIds) throws IOException {
        ContentFiles files = new ContentFiles(directory);
        Translations<LocalFee.Text> texts = Translations.read(files, TRANSLATIONS, "fee_id", row ->
                new LocalFee.Text(row.required("name"), row.required("reason"), row.required("applies_to")));
        List<LocalFee> fees = new ArrayList<>();
        files.forEachRow(LOCAL_FEES, row -> {
            LocalFee fee = fee(row, destinationIds, texts);
            for (LocalFee other : fees) {
                if (other.id().equals(fee.id())) {
                    check(other.destinationId().equals(fee.destinationId())
                            && other.obligation() == fee.obligation(), "rows of one fee_id must describe one fee");
                    check(!other.overlaps(fee), "dates overlap with another row of the same fee");
                }
            }
            fees.add(fee);
        });
        texts.checkAgainst(fees.stream().map(LocalFee::id).collect(Collectors.toSet()), files);
        files.failOnProblems();
        return List.copyOf(fees);
    }

    private static LocalFee fee(ContentRow row, Set<String> destinationIds, Translations<LocalFee.Text> texts) {
        String id = row.requiredId("fee_id");
        Unit unit = row.requiredCode("unit", Unit.values(), Unit::code);
        BigDecimal rate = row.optionalAmount("rate");
        BigDecimal freeBelow = row.optionalAmount("free_below");
        String currency = row.optionalCurrency("currency");
        boolean isMoney = unit != Unit.LODGING_PERCENT;
        check(currency != null || !(isMoney && rate != null || freeBelow != null), "currency is empty");
        LocalDate from = row.optionalDate("valid_from");
        LocalDate to = row.optionalDate("valid_to");
        check(from == null || to == null || !to.isBefore(from), "valid_to is before valid_from");
        return new LocalFee(
                id,
                row.requiredOneOf("destination_id", destinationIds),
                row.requiredCode("obligation", Obligation.values(), Obligation::code),
                unit, rate, currency, row.optionalInteger("max_nights"), freeBelow,
                from, to, row.source(), texts.of(id));
    }
}
