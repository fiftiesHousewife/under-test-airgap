package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.analysis;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Branches;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.CallTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Collected;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.FieldRead;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Merge;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Operation;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Unknown;
import java.util.HashMap;
import java.util.Map;

// A term too large to keep, cut down part by part: each part gets its share of the room
final class Pruning {

    private static final Map<Class<?>, Cutting> BY_KIND = new HashMap<>();

    static {
        BY_KIND.put(Merge.class, Pruning::merge);
        BY_KIND.put(CallTo.class, Pruning::call);
        BY_KIND.put(FieldRead.class, (e, room, d) -> new FieldRead(((FieldRead) e).getField(),
                Sizes.pruned(((FieldRead) e).getReceiver(), room - 1, d + 1)));
        BY_KIND.put(Operation.class, Pruning::operation);
        BY_KIND.put(Collected.class, (e, room, d) -> new Collected(((Collected) e).getMade(),
                Sizes.pruned(((Collected) e).getElements(), room - 1, d + 1)));
    }

    private Pruning() {
    }

    static Term of(final Term e, final int room, final int depth) {
        return BY_KIND.getOrDefault(e.getClass(), (ignoredTerm, ignoredRoom, ignoredDepth) -> new Unknown("big"))
                .cut(e, room, depth);
    }

    private static Term merge(final Term e, final int room, final int depth) {
        final int share = (room - 1) / ((Merge) e).getValues().size();
        return new Merge(Branches.each(((Merge) e).getValues(), x -> Sizes.pruned(x, share, depth + 1)));
    }

    private static Term call(final Term e, final int room, final int depth) {
        final CallTo c = (CallTo) e;
        final int parts = c.getArguments().size() + (c.getReceiver() == null ? 0 : 1);
        final int share = parts == 0 ? 0 : (room - 1) / parts;
        return c.toBuilder()
                .receiver(Sizes.pruned(c.getReceiver(), share, depth + 1))
                .arguments(Branches.each(c.getArguments(), x -> Sizes.pruned(x, share, depth + 1)))
                .build();
    }

    private static Term operation(final Term e, final int room, final int depth) {
        final Operation o = (Operation) e;
        return new Operation(o.getOperator(), Sizes.pruned(o.getLeft(), (room - 1) / 2, depth + 1),
                Sizes.pruned(o.getRight(), (room - 1) / 2, depth + 1));
    }

    private interface Cutting {
        Term cut(Term e, int room, int depth);
    }
}
