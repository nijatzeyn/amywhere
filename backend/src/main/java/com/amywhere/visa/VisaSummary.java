package com.amywhere.visa;

import com.amywhere.common.LocalMoney;
import com.amywhere.common.Maybe;
import com.amywhere.common.Missing;
import com.amywhere.common.MoneyRange;
import com.amywhere.common.SourceStatus;
import com.amywhere.common.WarningLevel;
import com.amywhere.content.Source;
import com.amywhere.exchangerate.AznConverter;
import java.time.LocalDate;
import java.util.Optional;

/**
 * {@code status} is about the country rule, {@code costSource} about the fees. {@code
 * serviceFeeIncluded} is false if a service fee exists but its amount is unknown, and null if there
 * is no service fee.
 */
public record VisaSummary(
        VisaRequirement requirement,
        SourceStatus status,
        WarningLevel warningLevel,
        Maybe<MoneyRange> cost,
        Boolean serviceFeeIncluded,
        Source costSource) {

    static VisaSummary from(VisaRule rule, LocalDate departOn, LocalDate today, AznConverter converter) {
        return new VisaSummary(
                rule.requirement(), rule.source().status(), rule.warningFor(departOn, today),
                cost(rule, converter), serviceFeeIncluded(rule), costSource(rule));
    }

    private static Boolean serviceFeeIncluded(VisaRule rule) {
        if (statusOf(rule, VisaField.SERVICE_FEE) == FieldStatus.Level.MISSING) {
            return false;
        }
        return rule.serviceFee() == null ? null : true;
    }

    /** Fee and service fee, as far as they are known. Without the fee itself there is no cost. */
    private static Maybe<MoneyRange> cost(VisaRule rule, AznConverter converter) {
        if (rule.requirement() == VisaRequirement.NONE) {
            return Maybe.of(MoneyRange.azn(0, 0));
        }
        if (rule.fee() == null) {
            return Maybe.missing(Missing.NO_DATA);
        }
        Optional<MoneyRange> total = inManats(rule.fee(), converter)
                .flatMap(fee -> rule.serviceFee() == null
                        ? Optional.of(fee)
                        : inManats(rule.serviceFee(), converter).map(fee::plus));
        return Maybe.of(total, Missing.SOURCE_UNAVAILABLE);
    }

    private static Optional<MoneyRange> inManats(LocalMoney money, AznConverter converter) {
        return converter.convert(money.amount(), money.amount(), money.currency());
    }

    private static Source costSource(VisaRule rule) {
        SourceStatus status = rule.source().status();
        for (VisaField field : new VisaField[] {VisaField.FEE, VisaField.SERVICE_FEE}) {
            FieldStatus.Level level = statusOf(rule, field);
            if (level == FieldStatus.Level.CONFLICTING) {
                return withStatus(rule, SourceStatus.CONFLICTING);
            }
            if (level == FieldStatus.Level.UNCONFIRMED) {
                status = SourceStatus.UNCONFIRMED;
            }
        }
        return withStatus(rule, status);
    }

    private static Source withStatus(VisaRule rule, SourceStatus status) {
        return new Source(rule.source().sourceUrl(), rule.source().checkedAt(), status);
    }

    private static FieldStatus.Level statusOf(VisaRule rule, VisaField field) {
        return rule.fieldStatuses().stream()
                .filter(status -> status.field() == field)
                .map(FieldStatus::status)
                .findFirst()
                .orElse(null);
    }
}
