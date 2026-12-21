package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;
import org.objectweb.asm.Handle;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.InvokeDynamicInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

/**
 * The application's methods a handler can call, read before path reading walks them, so where path reading stops
 * depends on the method alone and not on the way it was reached: each method's fewest calls from the handler, and the
 * groups of methods that call each other, recursion among them. A call to a method too many calls from the handler,
 * or to one in the caller's own group, is cut wherever it is met. A call's methods are those the dispatch gives, and a
 * lambda's the method it runs; only the application's methods are followed.
 */
public final class CallGraph {

    private final ClassIndex classes;
    private final Dispatch dispatch;
    private final Map<MethodRef, List<MethodRef>> callees = new LinkedHashMap<>();
    private final Map<MethodRef, Integer> distances = new LinkedHashMap<>();
    private final Map<MethodRef, Integer> groups;
    private final List<MethodRef> atDepth = new ArrayList<>();
    private final MethodRef from;

    private CallGraph(final Dispatch dispatch, final MethodRef handler, final int deepest) {
        this.classes = dispatch.classIndex();
        this.dispatch = dispatch;
        this.from = handler;
        reach(handler, deepest);
        this.groups = Components.of(callees);
    }

    /**
     * @param handler the method handling the endpoint
     * @param deepest the most calls from the handler a method is followed at
     * @return the methods the handler reaches within that many calls
     */
    public static CallGraph of(final Dispatch dispatch, final MethodRef handler, final int deepest) {
        return new CallGraph(dispatch, handler, deepest);
    }

    public MethodRef root() {
        return from;
    }

    /**
     * @return whether a call from the caller to the method is cut: one to a method too many calls from the root, from
     *     a method outside the graph (a class's static initialiser), or within a group of methods that call each other
     *     to one no further from the root than the caller, so a walk down a recursion ends
     */
    public boolean isCut(final MethodRef caller, final MethodRef method) {
        if (!distances.containsKey(method) || !distances.containsKey(caller)) {
            return true;
        }
        return groups.get(method).equals(groups.get(caller)) && distance(method) <= distance(caller);
    }

    /** @return the fewest calls from the handler to the method, or -1 where it is not reached within the most */
    public int distance(final MethodRef method) {
        return distances.getOrDefault(method, -1);
    }

    private void reach(final MethodRef handler, final int deepest) {
        final Deque<MethodRef> next = new ArrayDeque<>(Collections.singleton(handler));
        distances.put(handler, 0);
        while (!next.isEmpty()) {
            final MethodRef m = next.removeFirst();
            final int d = distances.get(m);
            callees.put(m, d < deepest ? calledBy(m) : leftCalling(m));
            callees.get(m)
                    .stream()
                    .filter(c -> distances.putIfAbsent(c, d + 1) == null)
                    .forEach(next::addLast);
        }
    }

    // A method at the most calls from the handler: its calls are not followed, and it is listed where it makes any
    private List<MethodRef> leftCalling(final MethodRef m) {
        if (!calledBy(m).isEmpty()) {
            atDepth.add(m);
        }
        return Collections.emptyList();
    }

    /** @return each method at the most calls from the handler whose own calls are not followed */
    public List<MethodRef> leftAtDepth() {
        return Collections.unmodifiableList(atDepth);
    }

    private List<MethodRef> calledBy(final MethodRef m) {
        final MethodNode node = classes.method(m.getOwner(), m.getName(), m.getDesc());
        if (node == null) {
            return Collections.emptyList();
        }
        return StreamSupport.stream(node.instructions.spliterator(), false)
                .flatMap(this::called)
                .distinct()
                .collect(Collectors.toList());
    }

    private Stream<MethodRef> called(final AbstractInsnNode insn) {
        if (insn instanceof MethodInsnNode && classes.names().contains(((MethodInsnNode) insn).owner)) {
            final MethodInsnNode mi = (MethodInsnNode) insn;
            return dispatch.targets(mi.owner, mi.name, mi.desc).stream();
        }
        return insn instanceof InvokeDynamicInsnNode
                ? Stream.of(Lambdas.handleOf((InvokeDynamicInsnNode) insn))
                        .filter(Objects::nonNull)
                        .filter(h -> classes.names().contains(h.getOwner()))
                        .map(CallGraph::refOf)
                : Stream.empty();
    }

    private static MethodRef refOf(final Handle h) {
        return new MethodRef(h.getOwner(), h.getName(), h.getDesc());
    }
}
