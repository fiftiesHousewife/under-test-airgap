package io.github.fiftieshousewife.airgap.testbench.explore.rules.kinds;

import io.github.fiftieshousewife.airgap.testbench.explore.request.RequestValues;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

// Values to try, or values refused: rules of equal firmness are joined, each value once, in the order first held. A
// value chosen meets values refused only if none of them is it; values to try judge nothing
final class Joined implements Kind {

    private final boolean refusing;

    private Joined(final boolean refusing) {
        this.refusing = refusing;
    }

    static Joined toTry() {
        return new Joined(false);
    }

    static Joined refused() {
        return new Joined(true);
    }

    @Override
    public boolean isMetBy(final Held rule, final RequestValues values) {
        return !refusing || !values.valueOf(rule.getFieldPath()).filter(rule.getValues()::contains).isPresent();
    }

    @Override
    public boolean isComparedAcrossSources() {
        return refusing;
    }

    @Override
    public <T extends Held> Optional<Combination<T>> combination(final List<T> sameRank) {
        final Set<String> values = new LinkedHashSet<>();
        sameRank.forEach(rule -> values.addAll(rule.getValues()));
        return Optional.of(new Combination<>(sameRank.get(0), new ArrayList<>(values)));
    }
}
