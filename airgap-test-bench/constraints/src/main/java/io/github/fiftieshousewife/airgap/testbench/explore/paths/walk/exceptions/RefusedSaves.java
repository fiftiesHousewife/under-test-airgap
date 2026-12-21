package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.exceptions;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.Flow;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.OpcodeNames;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.TypeHierarchy;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.Value;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.TryCatchBlockNode;
import org.objectweb.asm.tree.TypeInsnNode;

/**
 * What a catch block throws in place of a save the database refused. A Spring Data repository refuses it with
 * DataIntegrityViolationException, which a block catching it or one of its superclasses catches. The innermost such
 * block around the save is followed along its branches: each exception it makes, and each one a method it calls
 * throws where that method's conditions on the caught exception's type hold for the refusal.
 */
public final class RefusedSaves {

    private final ErrorMappers mappers;
    private final TypeHierarchy types;

    @SuppressFBWarnings(value = "EI_EXPOSE_REP2", justification = "The walk's own mappers and types, shared")
    public RefusedSaves(final ErrorMappers mappers, final TypeHierarchy types) {
        this.mappers = mappers;
        this.types = types;
    }

    /**
     * @param calledThrows what a call in the handler may throw, each with its conditions in the called method's terms
     * @return what the innermost block around the instruction that catches the refusal throws in its place, where
     *     everything it may throw ends the request with one status; else null
     */
    public String thrownInPlace(
            final Flow flow, final int i, final Function<MethodInsnNode, List<Thrown>> calledThrows) {
        final MethodNode m = flow.method();
        return m.tryCatchBlocks.stream()
                .filter(t -> CatchBlocks.covers(m, t, i) && (t.type == null || RefusalTypes.catches(t.type)))
                .findFirst()
                .map(t -> withOneStatus(thrownFrom(flow, t, calledThrows)))
                .orElse(null);
    }

    // Each instruction the handler reaches, along its branches, up to where it throws, returns or jumps back into
    // the method's own flow
    private List<String> thrownFrom(
            final Flow flow, final TryCatchBlockNode t, final Function<MethodInsnNode, List<Thrown>> calledThrows) {
        final CaughtSlots caught = new CaughtSlots(flow, t.handler);
        final List<String> out = new ArrayList<>();
        final Set<AbstractInsnNode> seen = new HashSet<>();
        final Deque<AbstractInsnNode> next = new ArrayDeque<>(Collections.singletonList(t.handler));
        while (!next.isEmpty()) {
            final AbstractInsnNode x = next.pop();
            if (seen.add(x)) {
                out.addAll(x instanceof MethodInsnNode
                        ? thrownByCall((MethodInsnNode) x, caught, calledThrows)
                        : madeHere(x));
                next.addAll(successors(x));
            }
        }
        return out;
    }

    private List<String> madeHere(final AbstractInsnNode x) {
        return x.getOpcode() == Opcodes.NEW && types.isThrowable(((TypeInsnNode) x).desc)
                ? Collections.singletonList(((TypeInsnNode) x).desc)
                : Collections.emptyList();
    }

    private static List<String> thrownByCall(
            final MethodInsnNode call, final CaughtSlots caught,
            final Function<MethodInsnNode, List<Thrown>> calledThrows) {
        final Set<Integer> slots = caught.of(call);
        return calledThrows.apply(call)
                .stream()
                .filter(x -> RefusalTypes.mayHold(x.getConditions(), slots))
                .map(Thrown::getType)
                .collect(Collectors.toList());
    }

    private static List<AbstractInsnNode> successors(final AbstractInsnNode x) {
        final List<AbstractInsnNode> out = new ArrayList<>();
        if (x instanceof JumpInsnNode && x.getOpcode() != Opcodes.GOTO) {
            out.add(((JumpInsnNode) x).label);
        }
        if (goesOn(x.getOpcode()) && x.getNext() != null) {
            out.add(x.getNext());
        }
        return out;
    }

    private static boolean goesOn(final int opcode) {
        return !OpcodeNames.ends(opcode) && opcode != Opcodes.GOTO;
    }

    private String withOneStatus(final List<String> types) {
        return types.stream().map(mappers::statusOf).distinct().count() == 1 ? types.get(0) : null;
    }

    /** An exception a called method may throw, and the conditions on its parameters under which it does. */
    @Value
    public static class Thrown {
        String type;
        List<Condition> conditions;
    }
}
