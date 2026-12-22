package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.BodyPaths;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.BodyRead;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.CallTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.ClassLiteral;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Collected;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Const;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.EachKey;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.FieldRead;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.FirstItem;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Joined;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.LambdaOf;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Merge;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Operation;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Param;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Shared;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.StaticRead;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;

// The value of each kind of term on the body held: a constant, a key or a field of the body, an element, a merge, a
// lambda, text joined, an operation, a static field, a parameter, a field of an object, and a call
final class KindValues {

    private final Map<Class<?>, Evaluator> byKind = new HashMap<>();
    private final Evaluating evaluating;
    private final StoredFields fields;
    private final Solve s;
    private Set<Term> bodyRoots = Collections.emptySet();

    KindValues(final Solve s, final Evaluating evaluating) {
        this.s = s;
        this.evaluating = evaluating;
        this.fields = new StoredFields(s);
        readsByKind();
        operationsByKind(new Operations(evaluating), new LoopMembers(s, evaluating));
    }

    private void readsByKind() {
        byKind.put(Const.class, (e, ignoredDepth) -> constant((Const) e));
        byKind.put(EachKey.class, (e, ignoredDepth) -> key((EachKey) e));
        byKind.put(BodyRead.class, (e, ignoredDepth) -> bodyRead((BodyRead) e));
        byKind.put(FirstItem.class, (e, d) -> first(evaluating.evaluate(((FirstItem) e).getOf(), d + 1)));
        byKind.put(StaticRead.class, (e, ignoredDepth) -> s.reflecting.instances.staticField((StaticRead) e));
        byKind.put(Param.class, (e, ignoredDepth) -> parameter((Param) e));
        byKind.put(FieldRead.class, (e, d) -> field((FieldRead) e, d));
    }

    private void operationsByKind(final Operations operations, final LoopMembers loops) {
        byKind.put(Collected.class, (e, d) -> loops.members((Collected) e, d));
        byKind.put(Shared.class, (e, d) -> evaluating.evaluate(((Shared) e).whole(), d));
        byKind.put(Merge.class, (e, d) -> s.merges.phi((Merge) e, d));
        byKind.put(LambdaOf.class, (e, d) -> lambda((LambdaOf) e, d));
        byKind.put(Joined.class, (e, d) -> operations.concat((Joined) e, d));
        byKind.put(Operation.class, (e, d) -> operations.op((Operation) e, d));
        byKind.put(CallTo.class, (e, d) -> evaluating.call((CallTo) e, d));
    }

    // While the condition the roots were found in is judged, each is the body, however the handler reached it
    <T> T rootedAt(final Set<Term> roots, final Supplier<T> f) {
        final Set<Term> saved = bodyRoots;
        try {
            bodyRoots = roots;
            return f.get();
        } finally {
            bodyRoots = saved;
        }
    }

    Object of(final Term e, final int d) throws Exception {
        final Evaluator how = bodyRoots.contains(e) ? (ignoredTerm, ignoredDepth) -> s.body : byKind.get(e.getClass());
        return how == null ? Solve.UNKNOWN : how.evaluate(e, d);
    }

    private Object constant(final Const c) {
        if (c.getValue() instanceof ClassLiteral) {
            return loaded((ClassLiteral) c.getValue());
        }
        return "float-const".equals(c.getValue()) ? Solve.UNKNOWN : c.getValue();
    }

    private Object loaded(final ClassLiteral c) {
        return s.reflecting.instances.loaded(c.getClassName()).<Object>map(k -> k).orElse(Solve.UNKNOWN);
    }

    private Object key(final EachKey e) {
        return s.key == null || e.getOf() != null && BodyPaths.mentionsBody(e.getOf()) ? Solve.UNKNOWN : s.key;
    }

    private Object bodyRead(final BodyRead e) {
        final String path = BodyPaths.path(e);
        if (path.contains("?")) {
            return Solve.UNKNOWN;
        }
        if ("has".equals(e.getHow())) {
            return s.bodyEdits.lookup(path, true) != null;
        }
        return s.bodyEdits.lookup(path, false);
    }

    private static Object first(final Object of) {
        if (!(of instanceof List)) {
            return Solve.UNKNOWN;
        }
        return ((List<?>) of).isEmpty() ? null : ((List<?>) of).get(0);
    }

    private Object lambda(final LambdaOf e, final int d) throws Exception {
        final List<Object> captured = new ArrayList<>();
        for (final Term x : e.getCaptured()) {
            captured.add(evaluating.evaluate(x, d + 1));
        }
        return s.reflecting.lambda(e, captured);
    }

    private Object parameter(final Param p) {
        if (p.getSlot() == s.bodyAt) {
            return s.versions.bodyText();
        }
        return p.getSlot() == 0 ? s.self : s.realArgs.getOrDefault(p.getSlot(), Solve.UNKNOWN);
    }

    private Object field(final FieldRead g, final int d) throws Exception {
        final Term stored = fields.storedBy(g);
        if (stored != null) {
            return evaluating.evaluate(stored, d + 1);
        }
        final Object recv = evaluating.evaluate(g.getReceiver(), d + 1);
        return recv == Solve.UNKNOWN || recv == null ? Solve.UNKNOWN : s.reflecting.instances.field(recv, g.getField());
    }

    // How one kind of term is evaluated, at a depth of nested terms
    @FunctionalInterface
    private interface Evaluator {

        @SuppressFBWarnings(value = "THROWS_METHOD_THROWS_CLAUSE_BASIC_EXCEPTION",
                justification = "Evaluating runs the application's own code, which may throw anything; the solve"
                        + " catches each where it judges a condition")
        Object evaluate(Term e, int d) throws Exception;
    }
}
