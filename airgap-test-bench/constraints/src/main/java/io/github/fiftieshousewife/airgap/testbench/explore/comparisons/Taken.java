package io.github.fiftieshousewife.airgap.testbench.explore.comparisons;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

// The values a comparison shows its field takes: the items or constants it was looked for among; each place of an
// array read at it; the other value of a boolean branched on; a value past the one it was ordered with (OrderedSides);
// else the values it was compared with. Never the value
// sent, and nothing from a list's size compared with a number, which is a count of items, not a value
final class Taken {

    private static final int MOST_PLACES = 50;
    private static final List<String> CLOSING = Arrays.asList("equals", "equalsIgnoreCase", "valueOf", "index",
            "branch");

    private Taken() {
    }

    static List<String> of(final Comparison comparison, final String sent) {
        if (OrderedSides.compares(comparison)) {
            return OrderedSides.of(comparison, sent);
        }
        return candidates(comparison).stream().filter(Objects::nonNull).filter(value -> !value.equals(sent))
                .collect(Collectors.toList());
    }

    // Whether the comparison shows a closed set its field's value belongs to: items it was looked for among, an
    // array's places, a boolean's two values, or a constant it was found equal to or not
    static boolean closes(final Comparison comparison) {
        return !comparison.getAmong().isEmpty() || CLOSING.contains(comparison.getKind());
    }

    // That set whole: the items looked among, each place, both booleans; else the values compared but the one sent
    static List<String> whole(final Comparison comparison, final String sent) {
        if (!comparison.getAmong().isEmpty()) {
            return comparison.getAmong().stream().filter(Objects::nonNull).collect(Collectors.toList());
        }
        if ("branch".equals(comparison.getKind())) {
            return Arrays.asList("true", "false");
        }
        return "index".equals(comparison.getKind()) ? places(comparison.getValues()) : of(comparison, sent);
    }

    private static List<String> candidates(final Comparison comparison) {
        if (!comparison.getAmong().isEmpty()) {
            return comparison.getAmong();
        }
        if ("index".equals(comparison.getKind())) {
            return places(comparison.getValues());
        }
        if ("branch".equals(comparison.getKind())) {
            return Collections.singletonList(String.valueOf(!Boolean.parseBoolean(comparison.getValues().get(0))));
        }
        return "size".equals(comparison.getRead()) ? Collections.emptyList() : comparison.getValues();
    }

    private static List<String> places(final List<String> values) {
        final List<String> places = new ArrayList<>();
        final int length = values.size() < 2 ? 0 : Integer.parseInt(values.get(1));
        for (int place = 0; place < Math.min(length, MOST_PLACES); place++) {
            places.add(String.valueOf(place));
        }
        return places;
    }
}
