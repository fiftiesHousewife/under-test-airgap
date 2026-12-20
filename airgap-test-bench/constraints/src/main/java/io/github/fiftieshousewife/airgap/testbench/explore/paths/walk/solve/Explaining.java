package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.PathTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.body.PathFields;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve.reflect.Thrown;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.CallTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Collected;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Merge;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

// Why each path is judged as it is, when the solve is asked to explain: each condition of the first path to each site
// still failing, or of every path to the sites the option names, with its value on the body chosen, the conditions of
// the branches a value was merged from, and what a run in the application threw on the way
final class Explaining {

    private static final int MOST_SITES = 5;
    private static final int MOST_NAMED = 40;
    private static final int LONGEST = 400;
    private final Solve s;

    Explaining(final Solve s) {
        this.s = s;
    }

    void explain(final List<PathTo> paths) {
        final String named = s.option("explain");
        if (!"yes".equals(named)) {
            paths.stream()
                    .filter(p -> String.valueOf(p.getSite()).contains(named))
                    .limit(MOST_NAMED)
                    .forEach(p -> s.out.println(values(p)));
            return;
        }
        final Set<String> sites = new LinkedHashSet<>();
        paths.stream()
                .filter(p -> s.judging.state(p) == State.FIRES)
                .filter(p -> sites.size() < MOST_SITES && sites.add(PathFields.id(p)))
                .forEach(p -> s.out.println(values(p)));
    }

    String values(final PathTo p) {
        return p.getConditions()
                .stream()
                .map(c -> String.format(Locale.ROOT, "    %s  =>  %s", Reports.shape(c), s.evaluating.eval(c))
                        + gates(c.getLeft()) + thrownBy(c.getLeft()) + thrownBy(c.getRight()))
                .collect(Collectors.joining("\n", s.judging.state(p) + ": " + s.reports.describe(p) + "\n", ""));
    }

    private String gates(final Term t) {
        if (t instanceof CallTo) {
            return gates(((CallTo) t).getReceiver());
        }
        if (t instanceof Collected) {
            return gates(((Collected) t).getElements());
        }
        if (!(t instanceof Merge) || ((Merge) t).getWhen() == null) {
            return "";
        }
        return ((Merge) t).getWhen()
                .stream()
                .flatMap(List::stream)
                .flatMap(List::stream)
                .map(c -> String.format(Locale.ROOT, "%n        when %s  =>  %s", Reports.shape(c),
                        s.evaluating.eval(c)))
                .collect(Collectors.joining());
    }

    private String thrownBy(final Term t) {
        final Object v = t == null ? null : s.evaluating.eval(t);
        if (!(v instanceof Thrown)) {
            return "";
        }
        final String text = String.valueOf(v);
        return "\n        " + (text.length() > LONGEST ? text.substring(0, LONGEST) : text);
    }
}
