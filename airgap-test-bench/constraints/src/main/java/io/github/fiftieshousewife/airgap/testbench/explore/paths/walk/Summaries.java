package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.MethodRef;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.FieldRead;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import java.util.stream.IntStream;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.analysis.AnalyzerException;

// Each method's summary; one too deep, called back into from below, or with no code is opaque. A summary is kept by
// what it depends on, the same whichever caller reached it first: its method, and its depth where a call under it was
// cut at the deepest; not at all where it calls back into a caller. A field's value is kept where nothing was cut
final class Summaries {

    private final Map<FieldRead, Term> fieldValues = new HashMap<>();
    private final Walker walker;
    private final Map<String, MethodSummary> done = new HashMap<>();
    private final List<Walking> stack = new ArrayList<>();
    private int walks;
    private int cuts;

    Summaries(final Walker walker) {
        this.walker = walker;
    }

    void clear() {
        done.clear();
        fieldValues.clear();
    }

    int analysed() {
        return walks;
    }

    // A bound reached other than the deepest calls': a value worked out under it is not kept for others
    void bounded() {
        cuts++;
    }

    Term fieldValue(final FieldRead read, final Supplier<Term> resolve) {
        final Term known = fieldValues.get(read);
        if (known != null) {
            return known;
        }
        final int before = cuts;
        final Term value = resolve.get();
        if (cuts == before) {
            fieldValues.put(read, value);
        }
        return value;
    }

    MethodSummary of(final MethodRef ref, final int depth) {
        final String key = ref.getOwner() + "." + ref.getName() + ref.getDesc() + (depth == 0 ? " handler" : "");
        final MethodSummary known = known(key, depth);
        if (known != null) {
            return known;
        }
        if (depth > Walker.MAX_DEPTH) {
            cutDeep();
            return MethodSummary.EMPTY;
        }
        if (callsBack(key)) {
            return MethodSummary.EMPTY;
        }
        return walked(key, ref, depth);
    }

    private MethodSummary known(final String key, final int depth) {
        final MethodSummary cutAt = done.containsKey(key) ? null : done.get(key + "@" + depth);
        if (cutAt != null) {
            cutDeep();
        }
        return cutAt == null ? done.get(key) : cutAt;
    }

    private void cutDeep() {
        cuts++;
        stack.get(stack.size() - 1).cutDeep = true;
    }

    private boolean callsBack(final String key) {
        final int caller = IntStream.range(0, stack.size())
                .filter(i -> stack.get(i).key.equals(key))
                .findFirst()
                .orElse(-1);
        if (caller < 0) {
            return false;
        }
        cuts++;
        final Walking top = stack.get(stack.size() - 1);
        top.callsBackTo = Math.min(top.callsBackTo, caller);
        return true;
    }

    private MethodSummary walked(final String key, final MethodRef ref, final int depth) {
        final MethodNode m = walker.method(ref.getOwner(), ref.getName(), ref.getDesc());
        if (isOpaque(m)) {
            return MethodSummary.EMPTY;
        }
        final Walking walking = new Walking(key);
        stack.add(walking);
        walks++;
        try {
            return keep(walking, new MethodWalk(walker, new MethodWalk.Walked(ref.getOwner(), m), depth).run(), depth);
        } catch (AnalyzerException e) {
            return MethodSummary.EMPTY;
        } finally {
            stack.remove(stack.size() - 1);
            passUp(walking);
        }
    }

    private MethodSummary keep(final Walking walking, final MethodSummary s, final int depth) {
        if (walking.callsBackTo >= stack.size() - 1) {
            done.put(walking.cutDeep ? walking.key + "@" + depth : walking.key, s);
        }
        return s;
    }

    private void passUp(final Walking walking) {
        if (stack.isEmpty()) {
            return;
        }
        final Walking caller = stack.get(stack.size() - 1);
        caller.cutDeep |= walking.cutDeep;
        caller.callsBackTo = Math.min(caller.callsBackTo, walking.callsBackTo);
    }

    private static boolean isOpaque(final MethodNode m) {
        return m == null || m.instructions.size() == 0 || m.name.startsWith("_persistence_")
                || m.name.startsWith("$$_hibernate");
    }

    // A method being walked: the shallowest caller it calls back into, and whether a call under it was cut deep
    private static final class Walking {
        final String key;
        int callsBackTo = Integer.MAX_VALUE;
        boolean cutDeep;

        Walking(final String key) {
            this.key = key;
        }
    }
}
