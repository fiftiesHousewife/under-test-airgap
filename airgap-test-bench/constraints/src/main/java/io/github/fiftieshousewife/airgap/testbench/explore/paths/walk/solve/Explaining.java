package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.body.PathFields;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.found.PathTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve.Judging.State;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve.reflect.Thrown;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.CallTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Collected;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Merge;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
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
                        + gates(c.getLeft(), new HashSet<>()) + thrownBy(c.getLeft()) + thrownBy(c.getRight()))
                .collect(Collectors.joining("\n", s.judging.state(p) + ": " + s.reports.describe(p) + "\n", ""));
    }

    // Each gate once, though the term may share it many times
    private String gates(final Term t, final Set<Term> shown) {
        if (t == null || !shown.add(t)) {
            return "";
        }
        if (!(t instanceof Merge) || ((Merge) t).getWhen() == null) {
            return innerOf(t).stream().map(x -> gates(x, shown)).collect(Collectors.joining());
        }
        return whenLines((Merge) t, shown)
                + ((Merge) t).getValues().stream().map(v -> gates(v, shown)).collect(Collectors.joining());
    }

    private String whenLines(final Merge gate, final Set<Term> shown) {
        return gate.getWhen()
                .stream()
                .flatMap(List::stream)
                .flatMap(List::stream)
                .map(c -> String.format(Locale.ROOT, "%n        when %s  =>  %s", Reports.shape(c),
                        s.evaluating.eval(c)) + gates(c.getLeft(), shown) + gates(c.getRight(), shown))
                .collect(Collectors.joining());
    }

    // The parts of a call or a collection a gate may sit in
    private static List<Term> innerOf(final Term t) {
        if (t instanceof CallTo) {
            final List<Term> parts = new ArrayList<>(((CallTo) t).getArguments());
            parts.add(((CallTo) t).getReceiver());
            return parts;
        }
        return t instanceof Collected ? Collections.singletonList(((Collected) t).getElements())
                : Collections.emptyList();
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
