package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.MethodRef;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.analysis.AnalyzerException;

// Each method's summary, walked once for each handler; a method too deep, already being walked, or with no code
// the walk can read is opaque
final class Summaries {

    private final Walker walker;
    private final Map<String, MethodSummary> done = new HashMap<>();
    private final Set<String> inProgress = new HashSet<>();
    private int walks;

    Summaries(final Walker walker) {
        this.walker = walker;
    }

    void clear() {
        done.clear();
    }

    int analysed() {
        return walks;
    }

    MethodSummary of(final MethodRef ref, final int depth) {
        final String key = ref.getOwner() + "." + ref.getName() + ref.getDesc();
        final MethodSummary known = done.get(key);
        if (known != null) {
            return known;
        }
        if (depth > Walker.MAX_DEPTH || !inProgress.add(key)) {
            return MethodSummary.EMPTY;
        }
        try {
            final MethodNode m = walker.method(ref.getOwner(), ref.getName(), ref.getDesc());
            return walked(key, new MethodWalk.Walked(ref.getOwner(), m), depth);
        } finally {
            inProgress.remove(key);
        }
    }

    private MethodSummary walked(final String key, final MethodWalk.Walked walked, final int depth) {
        if (isOpaque(walked.method)) {
            return MethodSummary.EMPTY;
        }
        try {
            walks++;
            final MethodSummary s = new MethodWalk(walker, walked, depth).run();
            done.put(key, s);
            return s;
        } catch (AnalyzerException e) {
            return MethodSummary.EMPTY;
        }
    }

    private static boolean isOpaque(final MethodNode m) {
        return m == null || m.instructions.size() == 0 || m.name.startsWith("_persistence_")
                || m.name.startsWith("$$_hibernate");
    }
}
