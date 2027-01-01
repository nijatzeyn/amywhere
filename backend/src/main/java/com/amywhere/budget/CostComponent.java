package com.amywhere.budget;

import com.amywhere.common.Maybe;
import com.amywhere.common.Missing;
import com.amywhere.common.MoneyRange;
import com.amywhere.common.SourceStatus;
import com.amywhere.content.Source;
import java.time.LocalDate;
import java.util.List;

/** One line of the cost breakdown. The low end is a thrifty trip, the high end an average one. */
public record CostComponent(
        CostKind kind, Maybe<MoneyRange> range, List<SourceResponse> sources, boolean sourcesDiffer) {

    public record SourceResponse(String url, LocalDate checkedAt, SourceStatus status) {
    }

    static CostComponent of(CostKind kind, Maybe<MoneyRange> range, List<Source> sources, boolean sourcesDiffer) {
        return new CostComponent(kind, range,
                sources.stream()
                        .map(source -> new SourceResponse(source.sourceUrl(), source.checkedAt(), source.status()))
                        .distinct()
                        .toList(),
                sourcesDiffer);
    }

    static CostComponent missing(CostKind kind, Missing reason) {
        return new CostComponent(kind, Maybe.missing(reason), List.of(), false);
    }
}
