package io.github.fiftieshousewife.airgap.testbench.explore.comparisons;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.Walker;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.MethodRef;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.run.CalledFrom;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.run.Passed;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

/**
 * Whether a request took a side of a gate, from the comparisons the agent kept for it: the comparison at the gate's
 * place, its line and the number {@link GateNumbers} gives it, as the agent numbers it, where every one kept there came
 * out the same, of those kept in the call that led into the gate's method, as the agent tells calls apart: by the
 * calling method and which of its calls it is. The side whose condition tests the relation the jump tests is taken
 * when it held, the other when it didn't; for a call returning a boolean, the side testing it with {@code != 0} when it
 * returned true. A gate whose condition reads the request is taken as the request took it too, so the sides are
 * for a run over the body that request sent, not one edited from it.
 */
public final class RecordedSides implements Function<Passed, Optional<Boolean>> {

    private final Walker walker;
    private final Map<String, List<Outcome>> byPlace;
    private final Map<MethodRef, Map<Integer, Integer>> numbers = new HashMap<>();

    /**
     * @param walker the classes the gates' methods are read from
     * @param comparisons the comparisons the agent kept for the request
     */
    public RecordedSides(final Walker walker, final List<Comparison> comparisons) {
        this.walker = walker;
        this.byPlace = comparisons.stream()
                .map(Comparison::getOutcome)
                .filter(o -> o.getPlace() != null)
                .collect(Collectors.groupingBy(Outcome::getPlace));
    }

    @Override
    public Optional<Boolean> apply(final Passed side) {
        final Integer number = numbers.computeIfAbsent(side.getMethod(), this::numbered).get(side.getGate().getAt());
        final List<Outcome> here = number == null ? Collections.emptyList()
                : inCall(byPlace.getOrDefault(placeOf(side, number), Collections.emptyList()), side);
        if (here.isEmpty() || !allAgree(here)) {
            return Optional.empty();
        }
        return SideTests.taken(here.get(0), side.getTaken().getWhen());
    }

    // The outcomes kept in the call the run went into the gate's method by: the call its caller made, or where that
    // caller is synthetic, as a lambda's body is, the call the nearest caller that isn't made, as an agent that leaves
    // such methods as they are keeps it; all of them in the handler, as the call that led to it is the framework's
    private List<Outcome> inCall(final List<Outcome> outcomes, final Passed side) {
        final List<CalledFrom> calls = side.leadingCalls();
        if (calls.isEmpty()) {
            return outcomes;
        }
        final Set<String> sites = Stream.concat(Stream.of(calls.get(0)), calls.stream()
                        .filter(c -> !isSynthetic(c.getCaller()))
                        .limit(1))
                .map(this::siteOf)
                .collect(Collectors.toSet());
        return outcomes.stream()
                .filter(o -> sites.contains(o.getSite()))
                .collect(Collectors.toList());
    }

    private boolean isSynthetic(final MethodRef m) {
        final MethodNode node = walker.method(m.getOwner(), m.getName(), m.getDesc());
        return node != null && (node.access & Opcodes.ACC_SYNTHETIC) != 0;
    }

    private String siteOf(final CalledFrom from) {
        final MethodRef caller = from.getCaller();
        final MethodNode node = walker.method(caller.getOwner(), caller.getName(), caller.getDesc());
        return String.format(Locale.ROOT, "%s.%s%s#%d", caller.getOwner().replace('/', '.'), caller.getName(),
                caller.getDesc(), node == null ? -1 : callsBefore(node, from.getAt()));
    }

    // The calls the method makes before the instruction at the place, a node's place past the method's instructions
    // being one of its instruction's further nodes, as a call that may fail has
    static long callsBefore(final MethodNode node, final int place) {
        return IntStream.range(0, place % node.instructions.size())
                .filter(i -> node.instructions.get(i) instanceof MethodInsnNode)
                .count();
    }

    private Map<Integer, Integer> numbered(final MethodRef method) {
        final MethodNode node = walker.method(method.getOwner(), method.getName(), method.getDesc());
        return node == null ? Collections.emptyMap() : GateNumbers.of(node);
    }

    private static String placeOf(final Passed side, final int number) {
        return String.format(Locale.ROOT, "%s.%s:%d#%d", side.getMethod().getOwner().replace('/', '.'),
                side.getMethod().getName(), side.getGate().getLine(), number);
    }

    private static boolean allAgree(final List<Outcome> here) {
        return here.stream().map(Outcome::getResult).distinct().count() == 1;
    }
}
