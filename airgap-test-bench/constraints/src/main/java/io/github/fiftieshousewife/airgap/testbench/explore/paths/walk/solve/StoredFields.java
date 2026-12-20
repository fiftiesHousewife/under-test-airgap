package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.MethodSummary;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.MethodRef;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.CallTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.FieldRead;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Param;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import org.objectweb.asm.Type;

// The argument a constructor stores in a final field, so a read of that field on the object it made is the argument
final class StoredFields {

    private final Map<FieldRead, Optional<Term>> stored = new HashMap<>();
    private final Solve s;

    StoredFields(final Solve s) {
        this.s = s;
    }

    Term storedBy(final FieldRead g) {
        if (!(g.getReceiver() instanceof CallTo) || !"<init>".equals(((CallTo) g.getReceiver()).getName())
                || s.walker.hasNoClasses()) {
            return null;
        }
        return stored.computeIfAbsent(g, this::argumentStored).orElse(null);
    }

    private Optional<Term> argumentStored(final FieldRead g) {
        final CallTo c = (CallTo) g.getReceiver();
        try {
            final MethodSummary summary = s.walker.summary(new MethodRef(c.getOwner(), "<init>", c.getDescriptor()), 0);
            final Term kept = summary.getStores().get(g.getField());
            if (!(kept instanceof Param) || !s.walker.isFinal(c.getOwner(), g.getField())) {
                return Optional.empty();
            }
            return argumentAt(c, ((Param) kept).getSlot());
        } catch (RuntimeException notRead) {
            return Optional.empty();
        }
    }

    // The argument passed in a local slot: slots count from 1, and a long or a double takes two
    private static Optional<Term> argumentAt(final CallTo c, final int wanted) {
        int slot = 1;
        final Type[] types = Type.getArgumentTypes(c.getDescriptor());
        for (int i = 0; i < c.getArguments().size() && i < types.length; i++) {
            if (slot == wanted) {
                return Optional.of(c.getArguments().get(i));
            }
            slot += types[i].getSize();
        }
        return Optional.empty();
    }
}
