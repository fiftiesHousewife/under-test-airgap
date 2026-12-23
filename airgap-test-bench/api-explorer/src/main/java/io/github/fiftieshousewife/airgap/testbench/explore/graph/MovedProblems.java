package io.github.fiftieshousewife.airgap.testbench.explore.graph;

import io.github.fiftieshousewife.airgap.agentapi.json.JsonWriting;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.text.FailureText;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

// Whether an edit moved a problem to another field, or round the earlier throw (see isAround). Moved: the earlier
// response listed one for a field it changed or left out, naming the field whole, as a value of its own, that the
// later lists no longer, and the later lists a new one not for any of those fields. Each problem is read with the
// values the edit changed blanked out, as a problem may echo the value sent and is not cleared by another value it
// echoes
final class MovedProblems {

    private static final String SENT = "?";

    private MovedProblems() {
    }

    static boolean isMoved(final GraphLoop.Ended earlier, final GraphLoop.Ended later) {
        final Set<String> fields = changed(earlier.getBody(), later.getBody());
        final Set<Object> values = fields.stream()
                .flatMap(f -> Stream.of(earlier.getBody().get(f), later.getBody().get(f)))
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        final List<Object> before = blanked(ListedProblems.listed(earlier.getSent().getResponse()), values);
        final List<Object> after = blanked(ListedProblems.listed(later.getSent().getResponse()), values);
        return isGoneFor(before, after, fields) && after.stream()
                .filter(problem -> !before.contains(problem))
                .anyMatch(problem -> !isFor(problem, fields));
    }

    // Whether the later request, sent with an edit made upstream of the earlier one's throw, lists other problems than
    // the earlier, for other fields and none for a field the edit changed: the edit was taken, and the code now checks
    // the fields it brings in
    static boolean isAround(final GraphLoop.Ended earlier, final GraphLoop.Ended later) {
        final Set<String> fields = changed(earlier.getBody(), later.getBody());
        final List<?> after = ListedProblems.listed(later.getSent().getResponse());
        return !after.equals(ListedProblems.listed(earlier.getSent().getResponse()))
                && after.stream().noneMatch(problem -> isFor(problem, fields))
                && after.stream().anyMatch(problem -> isFor(problem, later.getBody().keySet()));
    }

    private static boolean isGoneFor(final List<Object> before, final List<Object> after, final Set<String> fields) {
        return before.stream()
                .filter(problem -> !after.contains(problem))
                .anyMatch(problem -> isFor(problem, fields));
    }

    private static Set<String> changed(final Map<String, Object> earlier, final Map<String, Object> later) {
        return Stream.concat(earlier.keySet().stream(), later.keySet().stream())
                .filter(k -> !Objects.equals(earlier.get(k), later.get(k)))
                .collect(Collectors.toSet());
    }

    private static List<Object> blanked(final List<?> problems, final Set<Object> values) {
        return problems.stream()
                .map(p -> blanked(p, values))
                .collect(Collectors.toList());
    }

    // The value with each part equal to one of the values given blanked: a number by its value, as a JSON reader may
    // read a whole number as a decimal; anything else as text
    static Object blanked(final Object v, final Set<Object> values) {
        if (v instanceof Map) {
            final Map<Object, Object> each = new LinkedHashMap<>();
            ((Map<?, ?>) v).forEach((k, x) -> each.put(k, blanked(x, values)));
            return each;
        }
        if (v instanceof List) {
            return blanked((List<?>) v, values);
        }
        return values.stream().anyMatch(sent -> isSame(v, sent)) ? SENT : v;
    }

    private static boolean isSame(final Object v, final Object sent) {
        if (v instanceof Number && sent instanceof Number) {
            return new BigDecimal(v.toString()).compareTo(new BigDecimal(sent.toString())) == 0;
        }
        return String.valueOf(v).equals(String.valueOf(sent));
    }

    private static boolean isFor(final Object problem, final Set<String> fields) {
        final Set<String> parts = FailureText.quotedValues(JsonWriting.of(problem));
        return fields.stream()
                .anyMatch(parts::contains);
    }
}
