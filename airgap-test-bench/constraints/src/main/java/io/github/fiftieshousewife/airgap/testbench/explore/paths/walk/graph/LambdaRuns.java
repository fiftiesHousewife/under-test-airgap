package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.MethodRef;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.CallTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Const;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.LambdaOf;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * Where a lambda runs: its own method, given what it captured and then the arguments of the interface's call that
 * runs it. An optional's orElseThrow or orElseGet runs the lambda it is given only when the optional is empty.
 */
public final class LambdaRuns {

    private LambdaRuns() {
    }

    /** @return whether a call of the type may run a lambda: a functional interface's may, a list's or JSON's not */
    public static boolean mayRunALambda(final String owner) {
        return owner.startsWith("java/util/function/")
                || !owner.startsWith("java/util/") && !owner.startsWith("com/google/gson/");
    }

    /** @return whether the call is an optional's, run with a lambda only when the optional is empty */
    public static boolean isOrElse(final String owner, final String name) {
        return "java/util/Optional".equals(owner) && ("orElseThrow".equals(name) || "orElseGet".equals(name));
    }

    /** @return whether the optional, the receiver of the call of the type, is empty or not */
    public static Condition isEmpty(final String owner, final Term optional, final boolean empty) {
        final CallTo call = CallTo.builder()
                .owner(owner)
                .name("isEmpty")
                .descriptor("()Z")
                .receiver(optional)
                .arguments(Collections.emptyList())
                .build();
        return new Condition("==", call, new Const(empty ? 1 : 0));
    }

    /** @return the method the lambda runs */
    public static MethodRef method(final LambdaOf l) {
        return new MethodRef(l.getOwner(), l.getName(), l.getDescriptor());
    }

    /**
     * @return the lambda's method's arguments by slot: what it captured, the receiver first for a method of an object,
     *     then the arguments given
     */
    public static Map<Integer, Term> actuals(final LambdaOf l, final List<Term> given) {
        final List<Term> all = new ArrayList<>(l.getCaptured());
        all.addAll(given);
        final Term receiver = l.isStatic() || all.isEmpty() ? null : all.remove(0);
        return CallTo.bySlot(l.getDescriptor(), receiver, all);
    }

    /** @return a call's arguments in order, its receiver left out */
    public static List<Term> arguments(final Map<Integer, Term> actuals, final boolean isStatic) {
        return new TreeMap<>(actuals).entrySet()
                .stream()
                .filter(e -> isStatic || e.getKey() > 0)
                .map(Map.Entry::getValue)
                .collect(Collectors.toList());
    }

    /** @return the lambda a call is given, the first if several */
    public static Optional<LambdaOf> given(final Map<Integer, Term> actuals) {
        return actuals.values()
                .stream()
                .filter(LambdaOf.class::isInstance)
                .map(LambdaOf.class::cast)
                .findFirst();
    }
}
