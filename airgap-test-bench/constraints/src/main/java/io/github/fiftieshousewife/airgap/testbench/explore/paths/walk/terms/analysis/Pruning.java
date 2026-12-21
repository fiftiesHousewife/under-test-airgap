package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.analysis;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Branches;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.CallTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Collected;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.FieldRead;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Merge;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Operation;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Terms;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Unknown;
import java.util.HashMap;
import java.util.Map;

/** A term too large to keep, cut down part by part: each part gets its share of the room. */
public final class Pruning {

    private static final Unknown BIG = new Unknown("big");
    private static final Map<Class<?>, Cutting> BY_KIND = new HashMap<>();

    static {
        BY_KIND.put(Merge.class, Pruning::merge);
        BY_KIND.put(CallTo.class, Pruning::call);
        BY_KIND.put(FieldRead.class, (e, room, d) -> new FieldRead(((FieldRead) e).getField(),
                pruned(((FieldRead) e).getReceiver(), room - 1, d + 1)));
        BY_KIND.put(Operation.class, Pruning::operation);
        BY_KIND.put(Collected.class, (e, room, d) -> new Collected(((Collected) e).getMade(),
                pruned(((Collected) e).getElements(), room - 1, d + 1)));
    }

    private Pruning() {
    }

    /**
     * @param room the most nodes it may keep
     * @param depth how deep in the term the change is
     * @return the term, with each part too large to keep replaced by an unknown
     */
    public static Term pruned(final Term e, final int room, final int depth) {
        if (Sizes.fits(e, room)) {
            return e;
        }
        if (room < 4 || depth > 40) {
            return new Unknown("big");
        }
        return BY_KIND.getOrDefault(e.getClass(), (ignoredTerm, ignoredRoom, ignoredDepth) -> new Unknown("big"))
                .cut(e, room, depth);
    }

    /**
     * @param returned what a called method returns, in its own terms
     * @param lifted the same in the caller's terms
     * @param call the call, kept where a part the called method kept whole had to be cut down in the caller's
     *     terms, so a field of what it returns can still be read through it
     * @return what the call returns, as the caller reads it
     */
    public static Term liftedOrCall(final Term returned, final Term lifted, final CallTo call) {
        return isCut(lifted) && !isCut(returned) ? call : lifted;
    }

    private static boolean isCut(final Term e) {
        return Terms.within(e).anyMatch(BIG::equals);
    }

    private static Term merge(final Term e, final int room, final int depth) {
        final int share = (room - 1) / ((Merge) e).getValues().size();
        return new Merge(Branches.each(((Merge) e).getValues(), x -> pruned(x, share, depth + 1)));
    }

    private static Term call(final Term e, final int room, final int depth) {
        final CallTo c = (CallTo) e;
        final int parts = c.getArguments().size() + (c.getReceiver() == null ? 0 : 1);
        final int share = parts == 0 ? 0 : (room - 1) / parts;
        return c.toBuilder()
                .receiver(pruned(c.getReceiver(), share, depth + 1))
                .arguments(Branches.each(c.getArguments(), x -> pruned(x, share, depth + 1)))
                .build();
    }

    private static Term operation(final Term e, final int room, final int depth) {
        final Operation o = (Operation) e;
        return new Operation(o.getOperator(), pruned(o.getLeft(), (room - 1) / 2, depth + 1),
                pruned(o.getRight(), (room - 1) / 2, depth + 1));
    }

    private interface Cutting {
        Term cut(Term e, int room, int depth);
    }
}
