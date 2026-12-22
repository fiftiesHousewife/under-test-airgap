package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.analysis;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.BodyPaths;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.BodyRead;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Merge;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Shared;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * The terms a condition reads the body from: each body read's parent that is no field of the body. However the handler
 * reaches the body, through its own objects or a library's parse, that term is the body wherever it appears.
 */
public final class BodyRoots {

    private static final int DEEPEST = 60;

    private BodyRoots() {
    }

    /** @return each term the condition's body reads read the body from */
    public static Set<Term> of(final Condition c) {
        final Set<Term> out = new HashSet<>();
        Stream.of(c.getLeft(), c.getRight()).forEach(t -> find(t, out, 0));
        return out;
    }

    // Its parts, and for a merge the sides of the conditions each value is taken under
    static List<Term> parts(final Term t) {
        final List<Term> parts = new ArrayList<>();
        t.withParts(p -> {
            parts.add(p);
            return p;
        });
        if (t instanceof Merge && ((Merge) t).getWhen() != null) {
            parts.addAll(conditionSides((Merge) t));
        }
        return parts;
    }

    private static void find(final Term t, final Set<Term> out, final int depth) {
        if (t == null || depth > DEEPEST) {
            return;
        }
        if (isTopRead(t)) {
            out.add(((BodyRead) t).getParent());
        }
        final Term whole = t instanceof Shared ? ((Shared) t).whole() : t;
        parts(whole).forEach(p -> find(p, out, depth + 1));
    }

    private static boolean isTopRead(final Term t) {
        return t instanceof BodyRead && BodyPaths.parentPath(((BodyRead) t).getParent(), 0) == null;
    }

    private static List<Term> conditionSides(final Merge m) {
        return m.getWhen()
                .stream()
                .flatMap(List::stream)
                .flatMap(List::stream)
                .flatMap(c -> Stream.of(c.getLeft(), c.getRight()))
                .collect(Collectors.toList());
    }
}
