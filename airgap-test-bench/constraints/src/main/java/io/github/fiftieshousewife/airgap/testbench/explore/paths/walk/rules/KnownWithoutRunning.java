package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.rules;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.Walker;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.MethodRef;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.found.MethodSummary;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.CallTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Merge;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Terms;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Unknown;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

// Whether a call into the application is known without running it: it makes an object, its method comes from a
// library's class, as an enum's name and equals do, or the one method it reaches, as path reading read it, returns a
// value holding nothing unknown, no merge whose conditions were lost and no call that isn't itself known
final class KnownWithoutRunning {

    private static final int DEEPEST = 8;
    private final Walker walker;
    private final Map<MethodRef, Boolean> known = new HashMap<>();

    KnownWithoutRunning(final Walker walker) {
        this.walker = walker;
    }

    boolean isIntoTheApplication(final Term t) {
        return t instanceof CallTo && walker.node(((CallTo) t).getOwner()) != null;
    }

    boolean isKnown(final CallTo c) {
        return isKnown(c, 0);
    }

    private boolean isKnown(final CallTo c, final int depth) {
        final MethodRef ref = new MethodRef(c.getOwner(), c.getName(), c.getDescriptor());
        final Boolean done = known.get(ref);
        if (done != null) {
            return done;
        }
        final boolean found = isMaking(c) || walker.isLibraryMethod(c.getOwner(), c.getName(), c.getDescriptor())
                || depth < DEEPEST && returnsKnown(walker.targets(c.getOwner(), c.getName(), c.getDescriptor()), depth);
        known.put(ref, found);
        return found;
    }

    // Making an object is a value, the object with what it was made with; what its constructor checks is walked
    // as sites of its own
    private static boolean isMaking(final CallTo c) {
        return "<init>".equals(c.getName());
    }

    private boolean returnsKnown(final List<MethodRef> targets, final int depth) {
        if (targets.size() != 1) {
            return false;
        }
        final MethodSummary s = walker.readSummary(targets.get(0));
        return s != null && (s.isReturnsThis() || Terms.within(s.getReturned()).noneMatch(t -> isOpaque(t, depth)));
    }

    private boolean isOpaque(final Term t, final int depth) {
        return isLost(t) || isIntoTheApplication(t) && !isKnown((CallTo) t, depth + 1);
    }

    // An unknown value, or a merge whose conditions were lost
    private static boolean isLost(final Term t) {
        return t instanceof Unknown || t instanceof Merge && ((Merge) t).getWhen() == null;
    }
}
