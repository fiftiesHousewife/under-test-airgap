package io.github.fiftieshousewife.airgap.testbench.explore.comparisons;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

// The values a comparison shows its field takes: the items or constants it was looked for among, the value sent too
// where it was found there, as the code knows it; each place of an array read at it; the other value of a boolean
// branched on; a value past the one it was ordered with (OrderedSides); else the values it was compared with but the
// one sent. Nothing from a list's size compared with a number, which is a count of items, not a value
final class Taken {

    private static final int MOST_PLACES = 50;
    private static final List<String> CLOSING = Arrays.asList("valueOf", "index", "branch");

    private Taken() {
    }

    static List<String> of(final Comparison comparison, final String sent) {
        if (OrderedSides.compares(comparison)) {
            return OrderedSides.of(comparison, sent);
        }
        if (!comparison.getAmong().isEmpty()) {
            return comparison.getAmong().stream().filter(Objects::nonNull).collect(Collectors.toList());
        }
        return candidates(comparison).stream().filter(Objects::nonNull).filter(value -> !value.equals(sent))
                .collect(Collectors.toList());
    }

    // Whether the comparison shows the whole closed set its field's value belongs to: an enum's constants, an
    // array's places, a boolean's two values. A constant it was found equal to or not, or a collection it was looked
    // for in, shows values the code knows, not every value it takes, so those are values to try
    static boolean closes(final Comparison comparison) {
        return CLOSING.contains(comparison.getKind());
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
