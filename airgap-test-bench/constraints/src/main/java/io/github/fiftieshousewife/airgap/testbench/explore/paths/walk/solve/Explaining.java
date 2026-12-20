package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.PathTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.body.PathFields;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve.reflect.Thrown;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

// Why each site still failing fails, when the solve is asked to explain: each condition of the first path to it,
// with its value on the body chosen, and what a run in the application threw on the way
final class Explaining {

    private static final int MOST_SITES = 5;
    private static final int LONGEST = 400;
    private final Solve s;

    Explaining(final Solve s) {
        this.s = s;
    }

    void explain(final List<PathTo> paths) {
        final Set<String> sites = new LinkedHashSet<>();
        paths.stream()
                .filter(p -> s.judging.state(p) == State.FIRES)
                .filter(p -> sites.size() < MOST_SITES && sites.add(PathFields.id(p)))
                .forEach(this::explain);
    }

    private void explain(final PathTo p) {
        s.out.println("why it fails: " + s.reports.describe(p));
        for (final Condition c : p.getConditions()) {
            s.out.println(String.format(Locale.ROOT, "    %s  %s", s.evaluating.eval(c), Reports.shape(c)));
            thrownBy(c.getLeft());
            thrownBy(c.getRight());
        }
    }

    private void thrownBy(final Term t) {
        final Object v = t == null ? null : s.evaluating.eval(t);
        if (v instanceof Thrown) {
            final String text = String.valueOf(v);
            s.out.println("        " + (text.length() > LONGEST ? text.substring(0, LONGEST) : text));
        }
    }
}
