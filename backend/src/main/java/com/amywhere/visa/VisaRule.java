package com.amywhere.visa;

import com.amywhere.common.AppLocale;
import com.amywhere.common.LocalMoney;
import com.amywhere.common.WarningLevel;
import com.amywhere.content.Source;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;

/** Visa rule for one citizenship and country. Null means that the value does not apply or is unknown. */
record VisaRule(
        String citizenship,
        String countryCode,
        VisaRequirement requirement,
        String applyCountryCode,
        DayRange processingDays,
        LocalMoney fee,
        LocalMoney serviceFee,
        Integer allowedStayDays,
        String officialUrl,
        int cutoffDays,
        int bufferDays,
        Integer opensMonthsBefore,
        Source source,
        List<FieldStatus> fieldStatuses,
        Map<AppLocale, VisaText> texts) {

    WarningLevel warningFor(LocalDate departOn, LocalDate today) {
        long daysLeft = ChronoUnit.DAYS.between(today, departOn);
        if (daysLeft < cutoffDays) {
            return WarningLevel.RED;
        }
        return daysLeft < bufferDays ? WarningLevel.YELLOW : WarningLevel.NONE;
    }

    /** First day an application is accepted; null if that is already possible or has no limit. */
    LocalDate opensAt(LocalDate departOn, LocalDate today) {
        if (opensMonthsBefore == null) {
            return null;
        }
        // minusMonths uses the last day of a shorter month, as the requirements ask.
        LocalDate opensAt = departOn.minusMonths(opensMonthsBefore);
        return opensAt.isAfter(today) ? opensAt : null;
    }

    /** Visa information is never hidden: without a translation the Azerbaijani text is shown. */
    AppLocale contentLocale(AppLocale requested) {
        return texts.containsKey(requested) ? requested : AppLocale.AZ;
    }
}
