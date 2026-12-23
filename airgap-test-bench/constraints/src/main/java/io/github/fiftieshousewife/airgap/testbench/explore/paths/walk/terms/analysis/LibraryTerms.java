package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.analysis;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.BodyRead;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Branches;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.CallTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Collected;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Const;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Each;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.FieldRead;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.FirstItem;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Joined;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Made;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Merge;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Operation;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Param;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Shared;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.StaticRead;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.IntPredicate;
import java.util.function.Predicate;

/**
 * Terms computed from known parameters, constants and the body's values and keys by calls outside the application:
 * the JDK's and libraries', with the JDK's statics and the objects of their types the code makes. Such a term needs
 * none of the application's objects, so a caller can take it in place of the call that returned it, and it can be
 * judged with no application running.
 */
public final class LibraryTerms {

    private static final int DEEPEST = 60;
    private static final Set<Class<?>> PLAIN = new HashSet<>(Arrays.asList(BodyRead.class, Const.class, Joined.class,
            Operation.class, Each.class, FirstItem.class, Merge.class));
    private final Predicate<String> isApplication;
    private final IntPredicate isKnownSlot;

    /**
     * @param isApplication whether a class, by its internal name, is the application's own
     * @param isKnown whether the parameter in a slot is known
     */
    public LibraryTerms(final Predicate<String> isApplication, final IntPredicate isKnown) {
        this.isApplication = isApplication;
        this.isKnownSlot = isKnown;
    }

    /** @return whether it holds nothing but known parameters, constants, the body's values and calls outside */
    public boolean computes(final Term t) {
        return firstOutside(t) == null;
    }

    /** @return the first part of it that needs the application's objects or an unknown parameter, or null if none */
    public Term firstOutside(final Term t) {
        return outside(t, 0);
    }

    private Term outside(final Term t, final int depth) {
        if (t == null) {
            return null;
        }
        if (t instanceof Shared) {
            return outside(((Shared) t).whole(), depth + 1);
        }
        if (Each.isBodyKey(t)) {
            return null;
        }
        return isPlain(t, depth) ? firstInParts(t, depth) : t;
    }

    private boolean isPlain(final Term t, final int depth) {
        return depth <= DEEPEST && (isPlainKind(t) || isInput(t));
    }

    private boolean isPlainKind(final Term t) {
        return PLAIN.contains(t.getClass()) || isOnBody(t) || isLibrarys(t);
    }

    private boolean isLibrarys(final Term t) {
        return isLibraryCall(t) || isLibraryStatic(t) || isLibraryMade(t);
    }

    private Term firstInParts(final Term t, final int depth) {
        return parts(t).stream()
                .map(p -> outside(p, depth + 1))
                .filter(Objects::nonNull)
                .findFirst()
                .orElse(null);
    }

    private boolean isInput(final Term t) {
        return t instanceof Param && isKnownSlot.test(((Param) t).getSlot());
    }

    // A static of the JDK's own classes, such as Boolean.TRUE: a constant, where another library's static may be state
    // the application set
    private static boolean isLibraryStatic(final Term t) {
        return t instanceof StaticRead && ((StaticRead) t).getOwner().startsWith("java/");
    }

    // An object or array of a type outside the application made in the code, or a collection of what was added to it
    private boolean isLibraryMade(final Term t) {
        final Made collected = t instanceof Collected ? ((Collected) t).getMade() : null;
        final Made made = t instanceof Made ? (Made) t : collected;
        return made != null && !isApplication.test(elementType(made.getType()));
    }

    // A type's internal name, an array's elements' for an array
    private static String elementType(final String type) {
        int start = 0;
        while (start < type.length() && type.charAt(start) == '[') {
            start++;
        }
        return type.substring(start);
    }

    private boolean isLibraryCall(final Term t) {
        return t instanceof CallTo && !isApplication.test(((CallTo) t).getOwner());
    }

    // What the body says of one of its fields, such as whether it is present
    private static boolean isOnBody(final Term t) {
        return t instanceof FieldRead && ((FieldRead) t).getReceiver() instanceof BodyRead;
    }

    // Its parts, and for a merge the sides of the conditions each value is taken under
    private static List<Term> parts(final Term t) {
        final List<Term> parts = new ArrayList<>();
        t.withParts(p -> {
            parts.add(p);
            return p;
        });
        if (t instanceof Merge) {
            parts.addAll(Branches.whenParts((Merge) t));
        }
        return parts;
    }
}
