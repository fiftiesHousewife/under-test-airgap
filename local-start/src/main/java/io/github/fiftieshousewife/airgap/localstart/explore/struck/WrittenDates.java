package io.github.fiftieshousewife.airgap.localstart.explore.struck;

import io.github.fiftieshousewife.airgap.localstart.explore.endpointsql.SentDates;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.UnaryOperator;

// How each field's dates are written, from what responses showed: in the pattern an error quoted for the field; else in
// the format a 2xx took first in this application, as an application nearly always takes one format throughout; else
// as the candidate is written; and once a format is struck off for the field, in the next of SentDates' formats not
// struck off. Only a date with no time that names one day is written afresh.
final class WrittenDates {

    private final Map<String, String> quotedFor = new HashMap<>();
    private final Map<String, Set<String>> struckFor = new HashMap<>();
    private String working;

    int quoted(final Map<String, String> patterns, final UnaryOperator<String> keyOf) {
        int fresh = 0;
        for (final Map.Entry<String, String> pattern : patterns.entrySet()) {
            if (!pattern.getValue().equals(quotedFor.put(keyOf.apply(pattern.getKey()), pattern.getValue()))) {
                fresh++;
            }
        }
        return fresh;
    }

    void struck(final String field, final String value) {
        SentDates.patternOf(value).ifPresent(pattern -> struckFor.computeIfAbsent(field, ignoredEach -> new HashSet<>())
                .add(pattern));
    }

    void accepted(final Collection<String> values) {
        if (working == null) {
            values.stream().map(SentDates::patternOf).filter(pattern -> pattern.isPresent()).findFirst()
                    .ifPresent(pattern -> working = pattern.get());
        }
    }

    String written(final String field, final String value) {
        return SentDates.patternOf(value).map(own -> SentDates.rewritten(value, quotedFor.getOrDefault(field,
                chosen(struckFor.getOrDefault(field, Collections.emptySet()), own)))).orElse(value);
    }

    private String chosen(final Set<String> notTaken, final String own) {
        if (working != null && !notTaken.contains(working)) {
            return working;
        }
        if (!notTaken.contains(own)) {
            return own;
        }
        return SentDates.patterns().stream().filter(pattern -> !notTaken.contains(pattern)).findFirst().orElse(own);
    }
}
