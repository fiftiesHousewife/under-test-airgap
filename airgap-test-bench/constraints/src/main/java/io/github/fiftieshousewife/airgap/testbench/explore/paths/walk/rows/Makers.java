package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.rows;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.MethodRef;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Deque;
import java.util.HashSet;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;
import org.objectweb.asm.Handle;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.InvokeDynamicInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

/**
 * The rows a handler makes: the entities its code saves through a repository, read from every call it can reach, an
 * interface's implementations and the lambdas it makes included.
 */
public final class Makers {

    private static final Set<String> SAVE_NAMES = new HashSet<>(Arrays.asList("save", "saveAndFlush", "saveAll",
            "persist", "merge"));
    private static final int MOST_METHODS = 20_000;
    private final DbRows rows;

    /** @param rows the stand-in database's rows, read through the application's mapping */
    public Makers(final DbRows rows) {
        this.rows = rows;
    }

    /**
     * @param handler the method a route runs
     * @return the internal names of the entities it saves
     */
    public Set<String> saves(final MethodRef handler) {
        final Set<String> saved = new TreeSet<>();
        final Set<MethodRef> seen = new HashSet<>();
        final Deque<MethodRef> next = new ArrayDeque<>();
        rows.walker().handling(handler);
        next.add(handler);
        while (!next.isEmpty() && seen.size() < MOST_METHODS) {
            final MethodRef at = next.poll();
            if (seen.add(at)) {
                calls(at).forEach(call -> visit(call, saved, next));
            }
        }
        return saved;
    }

    // A save adds its entity; any other call is followed into each method it may run
    private void visit(final MethodRef call, final Set<String> saved, final Deque<MethodRef> next) {
        final String entity = SAVE_NAMES.contains(call.getName()) ? rows.entities.entityOf(call.getOwner()) : null;
        if (entity != null) {
            saved.add(entity);
            return;
        }
        next.addAll(rows.walker().targets(call.getOwner(), call.getName(), call.getDesc()));
    }

    // The calls a method makes, and the methods its lambdas run
    private Stream<MethodRef> calls(final MethodRef at) {
        final MethodNode m = rows.walker().method(at.getOwner(), at.getName(), at.getDesc());
        if (m == null) {
            return Stream.empty();
        }
        return Arrays.stream(m.instructions.toArray())
                .map(Makers::called)
                .filter(c -> c != null);
    }

    private static MethodRef called(final AbstractInsnNode i) {
        if (i instanceof MethodInsnNode) {
            final MethodInsnNode call = (MethodInsnNode) i;
            return new MethodRef(call.owner, call.name, call.desc);
        }
        return i instanceof InvokeDynamicInsnNode ? lambda((InvokeDynamicInsnNode) i) : null;
    }

    private static MethodRef lambda(final InvokeDynamicInsnNode i) {
        return Arrays.stream(i.bsmArgs)
                .filter(a -> a instanceof Handle)
                .map(a -> (Handle) a)
                .map(h -> new MethodRef(h.getOwner(), h.getName(), h.getDesc()))
                .findFirst()
                .orElse(null);
    }
}
