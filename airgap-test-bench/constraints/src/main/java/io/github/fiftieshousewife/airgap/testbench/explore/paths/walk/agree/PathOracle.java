package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.agree;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import java.util.HashSet;
import java.util.Set;
import java.util.function.Function;

// A path as the body a run is given: a condition whose text is one of the path's holds, any other is undecided. Keeps
// the text of each condition the run met, in the handler's terms, so a path's condition no gate holds can be named
final class PathOracle implements Function<Condition, Object> {

    static final Object UNDECIDED = new Object();
    final Set<String> met = new HashSet<>();
    private final Set<String> held;

    PathOracle(final ExpectedPath path) {
        this.held = new HashSet<>(path.getConditions());
    }

    @Override
    public Object apply(final Condition c) {
        final String text = String.valueOf(c);
        met.add(text);
        return held.contains(text) ? Boolean.TRUE : UNDECIDED;
    }
}
