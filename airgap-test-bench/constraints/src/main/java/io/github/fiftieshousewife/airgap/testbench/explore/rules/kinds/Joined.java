package io.github.fiftieshousewife.airgap.testbench.explore.rules.kinds;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

// Values to try, or values refused: rules of equal rank are joined, each value once, in the order first held
final class Joined implements Kind {

    @Override
    public <T extends Held> Optional<Combination<T>> combined(final List<T> sameRank) {
        final Set<String> values = new LinkedHashSet<>();
        sameRank.forEach(rule -> values.addAll(rule.getValues()));
        return Optional.of(new Combination<>(sameRank.get(0), new ArrayList<>(values)));
    }
}
