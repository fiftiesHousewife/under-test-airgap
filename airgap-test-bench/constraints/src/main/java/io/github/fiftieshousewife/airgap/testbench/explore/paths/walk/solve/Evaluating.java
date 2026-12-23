package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.SwitchCases;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.loops.Rounds;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve.reflect.Comparing;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve.reflect.Thrown;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve.reflect.Undecided;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.BodyPaths;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.BodyRead;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.CallTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Each;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;
import java.util.regex.Pattern;

// A condition or a value evaluated on the body held, with the application's own objects and methods where needed
final class Evaluating {

    private static final int DEEPEST = 40;
    private static final Pattern SPECIAL = Pattern.compile("switch|not |throws|returns");
    private static final Pattern NUMBER = Pattern.compile("-?\\d+(\\.\\d+)?");
    private final KindValues kinds;
    private final Solve s;

    Evaluating(final Solve s) {
        this.s = s;
        this.kinds = new KindValues(s, this);
    }

    Object eval(final Condition c) {
        final Object at = s.versions.keyed(c);
        final Map<Object, Object> conds = s.versions.version().conds;
        final Object known = conds.getOrDefault(at, BodyVersions.MISSING);
        return known != BodyVersions.MISSING ? known : s.versions.remembered(conds, at, judged(c));
    }

    Object eval(final Term e) {
        try {
            return evaluate(e, 0);
        } catch (Throwable t) {
            return Solve.UNKNOWN;
        }
    }

    // For the run: a condition on the body given, in the loops the run is in, each holding its item or key
    Object judgedOn(final Map<String, Object> body, final Condition c, final Rounds rounds) {
        return on(body, () -> s.merges.members.items.within(rounds, () -> eval(c)));
    }

    // For the run: how many items the loop goes over on the body given, in the loops the run is in
    Object counted(final Map<String, Object> body, final Each loop, final Rounds rounds) {
        return on(body, () -> s.merges.members.items.within(rounds, () -> s.merges.members.items.count(loop)));
    }

    // For the run: the item the loop holds on the body given, in the rounds with its own pass; none if undecided
    Optional<Object> heldBy(final Map<String, Object> body, final Each loop, final Rounds rounds) {
        final Object item = on(body, () -> s.merges.members.items.within(rounds,
                () -> s.merges.members.items.item(loop)));
        return item == Solve.UNKNOWN ? Optional.empty() : Optional.of(item);
    }

    <T> T on(final Map<String, Object> body, final Supplier<T> f) {
        final Map<String, Object> saved = s.body;
        try {
            s.body = body;
            return f.get();
        } finally {
            s.body = saved;
        }
    }

    Object judged(final Condition c) {
        if (!BodyPaths.mentionsBody(c.getLeft()) && !BodyPaths.mentionsBody(c.getRight())) {
            return compared(c, eval(c.getLeft()), eval(c.getRight()));
        }
        return SPECIAL.matcher(c.getOperator()).lookingAt() ? specialCase(c) : onBody(c);
    }

    // A switch, which no single value decides; a value not of a JSON type; or whether a call throws or returns
    private Object specialCase(final Condition c) {
        final String op = c.getOperator();
        if (op.startsWith("switch")) {
            return SwitchCases.takes(op, Comparing.norm(eval(c.getLeft())))
                    .<Object>map(taken -> taken)
                    .orElse(Solve.UNKNOWN);
        }
        if (op.startsWith("not ")) {
            return notOfType(op.substring(4), eval(c.getLeft()));
        }
        final Object threw = s.calling.probeThrows(c.getLeft());
        return op.startsWith("throws") || !(threw instanceof Boolean) ? threw : !(Boolean) threw;
    }

    private Object onBody(final Condition c) {
        final Object a = eval(c.getLeft());
        final Object b = eval(c.getRight());
        if (a == Solve.UNKNOWN || b == Solve.UNKNOWN) {
            return Solve.UNKNOWN;
        }
        return a instanceof Thrown || b instanceof Thrown ? Solve.THROWS : Comparing.compare(c.getOperator(), a, b);
    }

    Object evaluate(final Term e, final int d) throws Exception {
        if (System.nanoTime() > s.deadline) {
            throw new Undecided("the solve's time limit");
        }
        return e == null || d > DEEPEST ? Solve.UNKNOWN : kinds.of(e, d);
    }

    Object call(final CallTo c, final int d) throws Exception {
        if (isSizeOfMissing(c, d)) {
            return 0;
        }
        final Object r = s.calling.called(c, d);
        return r instanceof Thrown && !BodyPaths.mentionsBody(c) ? Solve.UNKNOWN : r;
    }

    private static Object compared(final Condition c, final Object a, final Object b) {
        return a == Solve.UNKNOWN || b == Solve.UNKNOWN ? Solve.UNKNOWN : Comparing.compare(c.getOperator(), a, b);
    }

    // Whether a value is not of a JSON type: an object, an array, or otherwise a number
    private static Object notOfType(final String type, final Object v) {
        if (v == null) {
            return Boolean.FALSE;
        }
        if (v == Solve.UNKNOWN) {
            return Solve.UNKNOWN;
        }
        if ("object".equals(type)) {
            return !(v instanceof Map);
        }
        return "array".equals(type) ? !(v instanceof List) : !isNumber(v);
    }

    private static boolean isNumber(final Object v) {
        return v instanceof Number || v instanceof String && NUMBER.matcher((String) v).matches();
    }

    private boolean isSizeOfMissing(final CallTo c, final int d) throws Exception {
        return "size".equals(c.getName())
                && c.getArguments().isEmpty()
                && c.getReceiver() instanceof BodyRead
                && evaluate(c.getReceiver(), d + 1) == null;
    }
}
