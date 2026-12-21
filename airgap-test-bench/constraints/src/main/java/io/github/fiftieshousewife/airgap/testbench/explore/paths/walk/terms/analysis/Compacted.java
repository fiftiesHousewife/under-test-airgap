package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.analysis;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.BodyPaths;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.BodyRead;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Branches;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.CallTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.FieldRead;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.FirstItem;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.LambdaOf;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Merge;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Param;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Shared;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Slots;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import java.util.HashMap;
import java.util.Map;

/** A term made small to keep: what a field is read from, unless it is the body or a parameter, kept once and shared. */
public final class Compacted {

    private static final int DEEPEST = 40;
    private static final Map<Class<?>, Compacting> BY_KIND = new HashMap<>();

    static {
        BY_KIND.put(FieldRead.class, Compacted::field);
        BY_KIND.put(BodyRead.class, Compacted::body);
        BY_KIND.put(Merge.class, Compacted::merge);
    }

    private Compacted() {
    }

    /**
     * @param depth how deep in the term the change is
     * @return the term made small
     */
    public static Term compact(final Term e, final int depth) {
        if (e == null || depth > DEEPEST) {
            return e;
        }
        return BY_KIND.getOrDefault(e.getClass(), Compacted::parts).of(e, depth);
    }

    private static Term merge(final Term e, final int depth) {
        final Merge m = (Merge) e;
        return new Merge(Branches.each(m.getValues(), x -> compact(x, depth + 1)), m.getWhen());
    }

    private static Term parts(final Term e, final int depth) {
        return hasCompactedParts(e) ? e.withParts(x -> compact(x, depth + 1)) : e;
    }

    // A call, an item and a lambda are compacted inside; an operation, a text joined from parts, a key and a
    // collection are kept as they are
    private static boolean hasCompactedParts(final Term e) {
        return e instanceof CallTo || e instanceof FirstItem || e instanceof LambdaOf;
    }

    private static Term field(final Term e, final int depth) {
        final FieldRead g = (FieldRead) e;
        final Term r = g.getReceiver();
        return !BodyPaths.mentionsBody(r) && !(r instanceof Param) && !(r instanceof Shared)
                ? new FieldRead(g.getField(), Slots.ref(r))
                : new FieldRead(g.getField(), compact(r, depth + 1));
    }

    private static Term body(final Term e, final int depth) {
        final BodyRead b = (BodyRead) e;
        return new BodyRead(b.getName(),
                BodyPaths.parentPath(b.getParent(), 0) == null ? null : compact(b.getParent(), depth + 1), b.getHow());
    }

    private interface Compacting {
        Term of(Term e, int depth);
    }
}
