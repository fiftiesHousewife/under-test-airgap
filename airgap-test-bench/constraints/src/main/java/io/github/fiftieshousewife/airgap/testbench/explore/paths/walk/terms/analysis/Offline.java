package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.analysis;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.BodyPaths;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.BodyRead;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.CallTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Const;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.EachKey;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.FieldRead;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.FirstItem;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Joined;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Merge;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Operation;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Shared;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Stream;

/**
 * Whether a condition can be judged with no application running: it reads the body, and holds nothing but the body's
 * values, constants, and calls of the JDK and libraries on them, any class that isn't the application's. The terms
 * {@link BodyRoots} finds are the body wherever they appear.
 */
public final class Offline {

    private static final int DEEPEST = 60;
    private static final Set<Class<?>> PLAIN = new HashSet<>(Arrays.asList(BodyRead.class, Const.class, Joined.class,
            Operation.class, EachKey.class, FirstItem.class, Merge.class));
    private final Set<Term> bodies;
    private final Predicate<String> isApplication;

    private Offline(final Condition c, final Predicate<String> isApplication) {
        this.isApplication = isApplication;
        this.bodies = BodyRoots.of(c);
    }

    /**
     * @param isApplication whether a class, by its internal name, is the application's own
     * @return whether it reads the body and holds only what can be judged with no application running
     */
    public static boolean decides(final Condition c, final Predicate<String> isApplication) {
        final boolean onBody = BodyPaths.mentionsBody(c.getLeft()) || BodyPaths.mentionsBody(c.getRight());
        return onBody && !blocking(c, isApplication).isPresent();
    }

    /**
     * @param isApplication whether a class, by its internal name, is the application's own
     * @return the first part of it that only the application running could judge, if there is one
     */
    public static Optional<Term> blocking(final Condition c, final Predicate<String> isApplication) {
        final Offline search = new Offline(c, isApplication);
        return Stream.of(c.getLeft(), c.getRight())
                .map(t -> search.blocking(t, 0))
                .filter(Objects::nonNull)
                .findFirst();
    }

    private Term blocking(final Term t, final int depth) {
        if (t == null || bodies.contains(t)) {
            return null;
        }
        if (t instanceof Shared) {
            return blocking(((Shared) t).whole(), depth + 1);
        }
        return isPlain(t, depth) ? firstInParts(t, depth) : t;
    }

    private boolean isPlain(final Term t, final int depth) {
        return depth <= DEEPEST && (PLAIN.contains(t.getClass()) || isLibraryCall(t) || isOnBody(t));
    }

    private Term firstInParts(final Term t, final int depth) {
        return BodyRoots.parts(t).stream()
                .map(p -> blocking(p, depth + 1))
                .filter(Objects::nonNull)
                .findFirst()
                .orElse(null);
    }

    // What the body says of one of its fields, such as whether it is present
    private static boolean isOnBody(final Term t) {
        return t instanceof FieldRead && ((FieldRead) t).getReceiver() instanceof BodyRead;
    }

    private boolean isLibraryCall(final Term t) {
        return t instanceof CallTo && !isApplication.test(((CallTo) t).getOwner());
    }
}
