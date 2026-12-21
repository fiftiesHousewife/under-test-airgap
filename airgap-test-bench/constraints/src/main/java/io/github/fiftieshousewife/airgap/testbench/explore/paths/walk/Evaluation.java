package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.MethodRef;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.found.MethodSummary;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.CallTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Joined;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.analysis.Constants;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

// Whether a condition can't hold, worked out where each input it depends on is a constant in the bytecode: a call into
// the application by the term its method was read to return, with the call's arguments in place, and a method of the
// JDK's value classes run on constants
final class Evaluation {

    private final MethodWalk w;
    private final Map<Condition, Boolean> never = new HashMap<>();
    private int nested;

    Evaluation(final MethodWalk w) {
        this.w = w;
    }

    // Read and kept in two steps, as working a condition out can ask about another
    boolean isNever(final Condition c) {
        final Boolean known = never.get(c);
        if (known != null) {
            return known;
        }
        final boolean fails = fails(c);
        never.put(c, fails);
        return fails;
    }

    private boolean fails(final Condition c) {
        if (c.getRight() == null) {
            return false;
        }
        final Object x = value(c.getLeft(), 0);
        final Object y = x == Constants.NOT_CONSTANT ? x : value(c.getRight(), 0);
        return Boolean.FALSE.equals(Constants.holds(c.getOperator(), x, y));
    }

    private Object value(final Term t, final int depth) {
        final Object known = Constants.constantValue(t);
        if (known != Constants.NOT_CONSTANT) {
            return known;
        }
        if (depth + nested > w.g.limits.getEvaluationDepth()) {
            w.reached("evaluationDepth", w.g.limits.getEvaluationDepth(), "a condition on constants left undecided");
            return known;
        }
        if (t instanceof Joined) {
            return joined((Joined) t, depth);
        }
        return t instanceof CallTo ? called((CallTo) t, depth) : Constants.NOT_CONSTANT;
    }

    private Object called(final CallTo c, final int depth) {
        return JdkValueCalls.isValueClass(c.getOwner()) ? run(c, depth) : returned(c, depth);
    }

    private Object run(final CallTo c, final int depth) {
        final List<Object> args = values(c.getArguments(), depth);
        final Object receiver = c.getReceiver() == null ? null : value(c.getReceiver(), depth + 1);
        return args == null || !isKnown(receiver) ? Constants.NOT_CONSTANT : JdkValueCalls.run(c, receiver, args);
    }

    private Object returned(final CallTo c, final int depth) {
        final MethodSummary s = onlySummary(c);
        return s == null || s.isReturnsThis() || s.getReturned() == null
                ? Constants.NOT_CONSTANT
                : inCaller(s.getReturned(), c, depth);
    }

    // Putting the caller's arguments in place works out the conditions of what the method merges, which may call it
    // again: those are as deep as this value, so the limit holds however deeply they are nested
    private Object inCaller(final Term returned, final CallTo c, final int depth) {
        nested += depth + 1;
        try {
            return value(w.substitution.subst(returned, c.actuals()), depth + 1);
        } finally {
            nested -= depth + 1;
        }
    }

    private MethodSummary onlySummary(final CallTo c) {
        final List<MethodRef> targets = w.g.classes.names().contains(c.getOwner()) && !"<init>".equals(c.getName())
                ? w.g.targets(c.getOwner(), c.getName(), c.getDescriptor())
                : Collections.emptyList();
        return targets.size() == 1 ? w.g.readSummary(targets.get(0)) : null;
    }

    // Of strings only: the bytecode holds a char or a boolean as an int, so another part's text is not known
    private Object joined(final Joined j, final int depth) {
        final List<Object> parts = values(j.getParts(), depth);
        final String[] pieces = j.getRecipe().split("\u0001", -1);
        if (!isOfStrings(parts) || pieces.length != parts.size() + 1 || j.getRecipe().indexOf('\u0002') >= 0) {
            return Constants.NOT_CONSTANT;
        }
        final StringBuilder out = new StringBuilder(pieces[0]);
        for (int k = 0; k < parts.size(); k++) {
            out.append(parts.get(k)).append(pieces[k + 1]);
        }
        return out.toString();
    }

    private static boolean isOfStrings(final List<Object> parts) {
        return parts != null && parts.stream().allMatch(String.class::isInstance);
    }

    private static boolean isKnown(final Object v) {
        return v != Constants.NOT_CONSTANT && v != Constants.SOME_OBJECT;
    }

    // Each term's constant, or null where any is not one
    private List<Object> values(final List<Term> terms, final int depth) {
        final List<Object> out = new ArrayList<>();
        for (final Term t : terms) {
            final Object v = value(t, depth + 1);
            if (!isKnown(v)) {
                return null;
            }
            out.add(v);
        }
        return out;
    }
}
