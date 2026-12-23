package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.loops.Items;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Collected;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Each;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Merge;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Param;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Terms;
import java.lang.reflect.Array;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.IntStream;

// The elements a loop collected, each the value of the branch it was reached by, for each key of the body where the
// loop runs over them; and the items loops over a list hold
final class LoopMembers {

    private static final Object NOT_REACHED = new Object();
    final Items items;
    private final Solve s;
    private final Evaluating evaluating;

    LoopMembers(final Solve s, final Evaluating evaluating) {
        this.s = s;
        this.evaluating = evaluating;
        this.items = new Items(this::listOf, Solve.UNKNOWN, (p, ways) -> s.merges.taken(p, ways));
    }

    // What a loop goes over: the body's own keys, as the map the application parses from the request's text is the
    // body, else the value of the list or the map
    private Object listOf(final Each loop) {
        return isOverTheBody(loop) ? new ArrayList<>(s.body.keySet()) : evaluating.eval(loop.getOf());
    }

    private boolean isOverTheBody(final Each loop) {
        return Each.isBodyKey(loop) && (loop.getOf() == null || Terms.within(loop.getOf())
                .anyMatch(t -> t instanceof Param && ((Param) t).getSlot() == s.bodyAt));
    }

    @SuppressFBWarnings(value = "THROWS_METHOD_THROWS_CLAUSE_BASIC_EXCEPTION",
            justification = "Evaluating runs the application's own code, which may throw anything; the solve catches"
                    + " each where it judges a condition")
    Object members(final Collected c, final int d) throws Exception {
        if (!isGated(c.getElements())) {
            return Solve.UNKNOWN;
        }
        final Merge p = (Merge) c.getElements();
        final String outer = s.key;
        final List<String> keys = keysOf(p, outer);
        final List<Object> out = new ArrayList<>();
        try {
            for (final String k : keys) {
                s.key = k;
                if (!collect(p, d, out)) {
                    return Solve.UNKNOWN;
                }
            }
        } finally {
            s.key = outer;
        }
        return asMade(c.getMade().getType(), out);
    }

    // An array's members as an array of its element type, where that is the JDK's, else of objects; a collection's as
    // a list
    private static Object asMade(final String type, final List<Object> members) {
        if (!type.startsWith("[")) {
            return members;
        }
        final Object array = Array.newInstance(elementClass(type.substring(1)), members.size());
        IntStream.range(0, members.size()).forEach(i -> Array.set(array, i, members.get(i)));
        return array;
    }

    private static Class<?> elementClass(final String type) {
        try {
            return type.startsWith("java/") ? Class.forName(type.replace('/', '.'), false, null) : Object.class;
        } catch (ClassNotFoundException notTheJdks) {
            return Object.class;
        }
    }

    // Each key of the body where the loop runs over them and no key is held already, else the key held
    private List<String> keysOf(final Merge p, final String outer) {
        return outer == null && p.text().contains("eachKey") ? new ArrayList<>(s.body.keySet())
                : Collections.singletonList(outer);
    }

    // Adds the value of each branch the loop's element was reached by, or is false if a branch is undecided
    @SuppressFBWarnings(value = "THROWS_METHOD_THROWS_CLAUSE_BASIC_EXCEPTION",
            justification = "Evaluating runs the application's own code, which may throw anything; the solve catches"
                    + " each where it judges a condition")
    private boolean collect(final Merge p, final int d, final List<Object> out) throws Exception {
        for (int j = 0; j < p.getValues().size(); j++) {
            final Object v = reachedValue(p, j, d);
            if (v == Solve.UNKNOWN) {
                return false;
            }
            if (v != NOT_REACHED) {
                out.add(v);
            }
        }
        return true;
    }

    // The value of a branch the element was reached by, not reached where its conditions do not hold
    private Object reachedValue(final Merge p, final int j, final int d) throws Exception {
        final Object reached = s.merges.holds(p.getWhen().get(j));
        if (!Boolean.TRUE.equals(reached)) {
            return reached == Solve.UNKNOWN ? Solve.UNKNOWN : NOT_REACHED;
        }
        return evaluating.evaluate(p.getValues().get(j), d + 1);
    }

    private static boolean isGated(final Term elements) {
        return elements instanceof Merge && ((Merge) elements).getWhen() != null;
    }
}
