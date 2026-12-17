package io.github.fiftieshousewife.airgap.testbench.explore.comparisons;

import java.util.List;
import java.util.Objects;

// Whether the value sent is one the code knows: the code found it equal to one of several values it compared it with
// in the same way, as a lookup of an enum's constants by name compares the name with each constant up to the one
// sent. A value found equal alone, as a name to a row's own, or beside a comparison of another kind or read, shows no
// value the code knows
final class FoundAmong {

    private FoundAmong() {
    }

    static boolean of(final List<Comparison> compared, final String sent) {
        return compared.stream()
                .filter(equal -> Taken.foundEqual(equal, sent))
                .anyMatch(equal -> compared.stream()
                        .anyMatch(other -> !Taken.foundEqual(other, sent) && sameWay(equal, other)));
    }

    private static boolean sameWay(final Comparison one, final Comparison other) {
        return one.getKind().equals(other.getKind()) && Objects.equals(one.getRead(), other.getRead());
    }
}
