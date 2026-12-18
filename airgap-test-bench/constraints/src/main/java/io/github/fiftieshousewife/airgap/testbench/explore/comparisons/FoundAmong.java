package io.github.fiftieshousewife.airgap.testbench.explore.comparisons;

import java.util.List;
import java.util.Objects;

// Whether the value sent is one the code knows: at one place the code found it equal and found other values not, as
// a lookup of an enum's constants by name compares the name with each constant up to the one sent. A value found
// equal at a place that found nothing else, as a name compared with a row's own, shows no value the code knows
final class FoundAmong {

    private static final String TRUE = "true";

    private FoundAmong() {
    }

    static boolean of(final List<Comparison> compared, final String sent) {
        return compared.stream()
                .filter(equal -> Taken.foundEqual(equal, sent) && TRUE.equals(equal.getOutcome().getResult()))
                .anyMatch(equal -> compared.stream().anyMatch(other -> samePlace(equal, other)
                        && "false".equals(other.getOutcome().getResult())));
    }

    private static boolean samePlace(final Comparison one, final Comparison other) {
        return one.getOutcome().getPlace() != null
                && Objects.equals(one.getOutcome().getPlace(), other.getOutcome().getPlace());
    }
}
