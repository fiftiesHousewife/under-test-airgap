package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.agree;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.found.PathTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import java.util.HashSet;
import java.util.Set;
import java.util.function.Function;

// A path as the body a run is given: a condition the path holds holds, any other is undecided. Keeps each condition
// the run met, in the handler's terms, so a path's condition no gate holds can be named
final class PathOracle implements Function<Condition, Object> {

    static final Object UNDECIDED = new Object();
    final Set<Condition> met = new HashSet<>();
    private final Set<Condition> held;

    PathOracle(final PathTo path) {
        this.held = new HashSet<>(path.getConditions());
    }

    @Override
    public Object apply(final Condition c) {
        met.add(c);
        return held.contains(c) ? Boolean.TRUE : UNDECIDED;
    }
}
