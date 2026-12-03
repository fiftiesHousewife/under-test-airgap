package io.github.fiftieshousewife.airgap.dialectcontracts;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

/** The lines of two snapshots that only one has, each marked by which, in the order of the line. */
public final class Differences {

    private Differences() {
    }

    /**
     * @param real what the migrations left in the real database
     * @param standIn what they left in H2 standing in for it
     * @return each line only the real database has, begun {@code - }, and each only H2 has, begun {@code + }
     */
    public static List<String> between(final List<String> real, final List<String> standIn) {
        final List<String> lines = new ArrayList<>();
        onlyIn(real, standIn).forEach(line -> lines.add("- " + line));
        onlyIn(standIn, real).forEach(line -> lines.add("+ " + line));
        lines.sort(Comparator.comparing((String line) -> line.substring(2)).thenComparing(Comparator.naturalOrder()));
        return lines;
    }

    // The lines of one list the other hasn't, in order
    static Stream<String> onlyIn(final List<String> lines, final List<String> other) {
        final Set<String> others = new HashSet<>(other);
        return lines.stream().filter(line -> !others.contains(line));
    }
}
