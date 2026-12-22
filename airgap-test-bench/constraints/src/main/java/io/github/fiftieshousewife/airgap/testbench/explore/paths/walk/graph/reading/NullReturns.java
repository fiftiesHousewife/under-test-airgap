package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.reading;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.MethodRef;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.MethodGraph;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.NodeKind;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.CallTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Const;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * A value a call to one of the application's methods gives, where one of that method's returns is of null, or of a
 * map's lookup, which is null where the map lacks the key.
 */
public final class NullReturns {

    private NullReturns() {
    }

    /**
     * @param graphOf a method's graph
     * @param isApplication whether a class, by its internal name, is the application's
     * @return whether a value is a call's whose method may return null
     */
    public static Predicate<Term> of(final Function<MethodRef, MethodGraph> graphOf,
            final Predicate<String> isApplication) {
        return v -> v instanceof CallTo && isApplication.test(((CallTo) v).getOwner())
                && returnsNull(graphOf.apply(ref((CallTo) v)));
    }

    private static MethodRef ref(final CallTo c) {
        return new MethodRef(c.getOwner(), c.getName(), c.getDescriptor());
    }

    private static boolean returnsNull(final MethodGraph g) {
        return g != null && g.getNodes()
                .stream()
                .anyMatch(n -> n.getKind() == NodeKind.RETURN && mayBeNull(n.getValue()));
    }

    private static boolean mayBeNull(final Term v) {
        return v instanceof Const ? ((Const) v).getValue() == null
                : v instanceof CallTo && "get".equals(((CallTo) v).getName())
                        && "java/util/Map".equals(((CallTo) v).getOwner());
    }
}
