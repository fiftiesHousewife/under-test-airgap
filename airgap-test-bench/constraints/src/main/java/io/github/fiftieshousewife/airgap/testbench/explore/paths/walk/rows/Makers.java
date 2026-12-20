package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.rows;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.MethodRef;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Deque;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;
import org.objectweb.asm.Handle;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.InvokeDynamicInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.TypeInsnNode;

/**
 * The rows a handler makes: the entities its code both constructs and saves through a repository, read from every
 * call it can reach, an interface's implementations, the lambdas it makes and a command handler chosen by the
 * request's constants included. A row it finds and saves again is changed, not made.
 */
public final class Makers {

    private static final Set<String> SAVE_NAMES = new HashSet<>(Arrays.asList("save", "saveAndFlush", "saveAll",
            "persist", "merge"));
    private static final int MOST_METHODS = 20_000;
    private final DbRows rows;
    private final Map<MethodRef, Boolean> written = new ConcurrentHashMap<>();

    /** @param rows the stand-in database's rows, read through the application's mapping */
    public Makers(final DbRows rows) {
        this.rows = rows;
    }

    /**
     * @param handler the method a route runs
     * @return the internal names of the entities it makes
     */
    public Set<String> saves(final MethodRef handler) {
        rows.walker().handling(handler);
        final Reach reach = new Reach();
        reach.next.add(handler);
        reached(reach);
        return reach.saved.stream()
                .filter(entity -> reach.made.stream().anyMatch(t -> isA(t, entity)))
                .collect(Collectors.toCollection(TreeSet::new));
    }

    /**
     * @param call a method the solve would run in the application
     * @return whether it saves a row, itself or through a method it can reach, so running it would write to the
     *     database
     */
    public boolean writes(final MethodRef call) {
        return written.computeIfAbsent(call, c -> {
            final Reach reach = new Reach();
            follow(c, reach);
            reached(reach);
            return !reach.saved.isEmpty();
        });
    }

    private void reached(final Reach reach) {
        while (!reach.next.isEmpty() && reach.seen.size() < MOST_METHODS) {
            final MethodRef at = reach.next.poll();
            final MethodNode m = reach.seen.add(at) ? rows.walker().method(at.getOwner(), at.getName(), at.getDesc())
                    : null;
            if (m != null) {
                Arrays.stream(m.instructions.toArray()).forEach(i -> visit(i, reach));
            }
        }
    }

    // A save adds its entity; any other call is followed into each method it may run; a new object or a factory's
    // result is a type made
    private void visit(final AbstractInsnNode i, final Reach reach) {
        made(i).ifPresent(reach.made::add);
        final MethodRef call = called(i);
        if (call != null) {
            follow(call, reach);
        }
    }

    private void follow(final MethodRef call, final Reach reach) {
        final String entity = SAVE_NAMES.contains(call.getName()) ? rows.entities.entityOf(call.getOwner()) : null;
        if (entity == null) {
            reach.next.addAll(rows.walker().targets(call.getOwner(), call.getName(), call.getDesc()));
        } else {
            reach.saved.add(entity);
        }
    }

    // The type an instruction makes: a new object's, or a static method's that returns an object of its own class
    private static Optional<String> made(final AbstractInsnNode i) {
        if (i.getOpcode() == Opcodes.NEW) {
            return Optional.of(((TypeInsnNode) i).desc);
        }
        return i.getOpcode() == Opcodes.INVOKESTATIC && ((MethodInsnNode) i).owner
                .equals(Type.getReturnType(((MethodInsnNode) i).desc).getInternalName())
                ? Optional.of(((MethodInsnNode) i).owner)
                : Optional.empty();
    }

    // Whether a type is the entity or one of its subclasses
    private boolean isA(final String type, final String entity) {
        String t = type;
        while (t != null && !t.equals(entity)) {
            final ClassNode n = rows.walker().node(t);
            t = n == null ? null : n.superName;
        }
        return Objects.equals(t, entity);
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

    // What a handler's calls reached: the methods seen and still to visit, the entities saved and the types made
    private static final class Reach {
        final Set<MethodRef> seen = new HashSet<>();
        final Deque<MethodRef> next = new ArrayDeque<>();
        final Set<String> saved = new TreeSet<>();
        final Set<String> made = new HashSet<>();
    }
}
