package io.github.fiftieshousewife.airgap.testbench.explore.mismatches;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

// The console's rows for the value source's mismatches: how many of each kind, then the commonest of each, by the
// rule broken or by the create and status, with how many tries met it
final class MismatchSummary {

    private static final int SHOWN = 10;

    private MismatchSummary() {
    }

    static List<String> of(final int tries, final List<Map<String, Object>> mismatches) {
        final List<Map<String, Object>> broken = ofKind(mismatches, "broken");
        final List<Map<String, Object>> unexplained = ofKind(mismatches, "unexplained");
        final List<String> rows = new ArrayList<>();
        rows.add(String.format(Locale.ROOT, "value source: %d tries read; %d values broke a rule the model decided, %d"
                + " failed creates' last tries met every rule (see %s)", tries, broken.size(), unexplained.size(),
                ValueMismatches.FILE));
        rows.addAll(commonest(broken, MismatchSummary::ruleBroken));
        rows.addAll(commonest(unexplained, line -> String.format(Locale.ROOT, "  unexplained: %s %s",
                line.get("create"), line.get("status"))));
        return rows;
    }

    private static String ruleBroken(final Map<String, Object> line) {
        final Map<?, ?> rule = (Map<?, ?>) line.get("rule");
        return String.format(Locale.ROOT, "  broken: %s %s %s %s from %s", line.get("create"), line.get("field"),
                rule.get("keyword"), rule.get("values"), rule.get("evidence"));
    }

    private static List<String> commonest(final List<Map<String, Object>> lines,
            final Function<Map<String, Object>, String> row) {
        return lines.stream()
                .collect(Collectors.groupingBy(row, Collectors.counting()))
                .entrySet()
                .stream()
                .sorted(Map.Entry.<String, Long>comparingByValue(Comparator.reverseOrder())
                        .thenComparing(Map.Entry.comparingByKey()))
                .limit(SHOWN)
                .map(entry -> String.format(Locale.ROOT, "%s (%d tries)", entry.getKey(), entry.getValue()))
                .collect(Collectors.toList());
    }

    private static List<Map<String, Object>> ofKind(final List<Map<String, Object>> mismatches, final String kind) {
        return mismatches.stream()
                .filter(line -> kind.equals(line.get("kind")))
                .collect(Collectors.toList());
    }
}
