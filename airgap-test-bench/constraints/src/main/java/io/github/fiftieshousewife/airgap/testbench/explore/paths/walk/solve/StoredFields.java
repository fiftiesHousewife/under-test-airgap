package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.MethodRef;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.found.MethodSummary;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.CallTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.FieldRead;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Param;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

// The argument a constructor stores in a field, so a read of that field on the object it made is the argument
final class StoredFields {

    private final Map<FieldRead, Optional<Term>> stored = new HashMap<>();
    private final Solve s;

    StoredFields(final Solve s) {
        this.s = s;
    }

    Term storedBy(final FieldRead g) {
        if (!(g.getReceiver() instanceof CallTo) || !"<init>".equals(((CallTo) g.getReceiver()).getName())
                || s.walker.classesIndexed() == 0) {
            return null;
        }
        return stored.computeIfAbsent(g, this::argumentStored).orElse(null);
    }

    private Optional<Term> argumentStored(final FieldRead g) {
        final CallTo c = (CallTo) g.getReceiver();
        try {
            final MethodSummary summary = s.walker.summary(new MethodRef(c.getOwner(), "<init>", c.getDescriptor()), 0);
            final Term kept = summary.getStores().get(g.getField());
            if (!(kept instanceof Param)) {
                return Optional.empty();
            }
            return argumentAt(c, ((Param) kept).getSlot());
        } catch (RuntimeException notRead) {
            return Optional.empty();
        }
    }

    // The argument passed in the slot, a constructor's receiver being the object it makes
    private static Optional<Term> argumentAt(final CallTo c, final int wanted) {
        return wanted == 0 ? Optional.empty() : Optional.ofNullable(c.actuals().get(wanted));
    }
}
