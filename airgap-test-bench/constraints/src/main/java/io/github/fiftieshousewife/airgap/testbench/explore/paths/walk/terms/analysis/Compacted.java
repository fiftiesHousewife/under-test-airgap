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

    private static final Map<Class<?>, Compacting> BY_KIND = new HashMap<>();

    static {
        BY_KIND.put(FieldRead.class, Compacted::field);
        BY_KIND.put(CallTo.class, Compacted::call);
        BY_KIND.put(BodyRead.class, Compacted::body);
        BY_KIND.put(FirstItem.class, (e, d) -> new FirstItem(compact(((FirstItem) e).getOf(), d + 1)));
        BY_KIND.put(Merge.class, (e, d) -> new Merge(Branches.each(((Merge) e).getValues(), x -> compact(x, d + 1)),
                ((Merge) e).getWhen()));
        BY_KIND.put(LambdaOf.class, Compacted::lambda);
    }

    private Compacted() {
    }

    /**
     * @param depth how deep in the term the change is
     * @return the term made small
     */
    public static Term compact(final Term e, final int depth) {
        if (e == null || depth > 40) {
            return e;
        }
        return BY_KIND.getOrDefault(e.getClass(), (x, ignoredDepth) -> x).of(e, depth);
    }

    private static Term field(final Term e, final int depth) {
        final FieldRead g = (FieldRead) e;
        final Term r = g.getReceiver();
        return !BodyPaths.mentionsBody(r) && !(r instanceof Param) && !(r instanceof Shared)
                ? new FieldRead(g.getField(), Slots.ref(r))
                : new FieldRead(g.getField(), compact(r, depth + 1));
    }

    private static Term call(final Term e, final int depth) {
        final CallTo c = (CallTo) e;
        return c.toBuilder()
                .receiver(compact(c.getReceiver(), depth + 1))
                .arguments(Branches.each(c.getArguments(), x -> compact(x, depth + 1)))
                .build();
    }

    private static Term body(final Term e, final int depth) {
        final BodyRead b = (BodyRead) e;
        return new BodyRead(b.getName(),
                BodyPaths.parentPath(b.getParent(), 0) == null ? null : compact(b.getParent(), depth + 1), b.getHow());
    }

    private static Term lambda(final Term e, final int depth) {
        final LambdaOf l = (LambdaOf) e;
        return l.toBuilder()
                .captured(Branches.each(l.getCaptured(), x -> compact(x, depth + 1)))
                .build();
    }

    private interface Compacting {
        Term of(Term e, int depth);
    }
}
