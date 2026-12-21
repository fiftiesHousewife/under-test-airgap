package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.BodyPaths;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.BodyRead;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Const;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Merge;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Param;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import java.util.Set;
import java.util.TreeSet;

/** Whether a value may be a member the body lacks, and the member a condition says is present or absent. */
public final class BodyPresence {

    private static final Const ZERO = new Const(0);
    private static final Const NULL = new Const(null);

    private BodyPresence() {
    }

    /** @return whether the value is a member read with get, or either null or one read from the body */
    public static boolean mayBeAbsent(final Term t) {
        if (t instanceof BodyRead) {
            return !"has".equals(((BodyRead) t).getHow());
        }
        return t instanceof Merge && ((Merge) t).getValues().contains(NULL) && BodyPaths.mentionsBody(t);
    }

    /** @return the path of the one member the term reads, or an empty text where it reads none or several */
    public static String pathOf(final Term t) {
        final Set<String> paths = new TreeSet<>();
        BodyPaths.collect(t, paths, 0);
        return paths.size() == 1 ? paths.iterator().next() : "";
    }

    /** @return the member a condition holds only where it is present, such as has(..) != 0, or null for none */
    public static String presentBy(final Condition c) {
        return c != null && "!=".equals(c.getOperator()) ? checked(c) : null;
    }

    /** @return the member a condition holds where it is absent, such as has(..) == 0 or get(..) == null, or null */
    public static String absentBy(final Condition c) {
        return c != null && "==".equals(c.getOperator()) ? checked(c) : null;
    }

    /** @return the parameter's name, or the path of the one member the term reads, or an empty text for neither */
    public static String keyOf(final Term t) {
        return t instanceof Param ? t.toString() : pathOf(t);
    }

    // The one member or parameter a comparison with zero or null reads
    private static String checked(final Condition c) {
        final boolean checks = ZERO.equals(c.getRight()) || NULL.equals(c.getRight());
        final String path = keyOf(c.getLeft());
        return checks && !path.isEmpty() ? path : null;
    }
}
