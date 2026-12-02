package io.github.fiftieshousewife.airgap.dialectcontracts;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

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
        final Set<String> inReal = new HashSet<>(real);
        final Set<String> inStandIn = new HashSet<>(standIn);
        final List<String> lines = new ArrayList<>();
        real.stream().filter(line -> !inStandIn.contains(line)).forEach(line -> lines.add("- " + line));
        standIn.stream().filter(line -> !inReal.contains(line)).forEach(line -> lines.add("+ " + line));
        lines.sort((one, other) -> one.substring(2).equals(other.substring(2)) ? one.compareTo(other)
                : one.substring(2).compareTo(other.substring(2)));
        return lines;
    }
}
