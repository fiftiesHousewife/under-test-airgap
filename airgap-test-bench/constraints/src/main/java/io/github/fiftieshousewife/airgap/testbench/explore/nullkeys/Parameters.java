package io.github.fiftieshousewife.airgap.testbench.explore.nullkeys;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;
import org.objectweb.asm.tree.analysis.Frame;
import org.objectweb.asm.tree.analysis.SourceValue;

// The parameter a method was passed a value by, from 0, as a value it didn't make itself
final class Parameters {

    private static final int MOST_STEPS = 8;
    private static final List<String> ROWS = Arrays.asList("java/sql/ResultSet",
            "org/springframework/jdbc/support/rowset/SqlRowSet");

    private Parameters() {
    }

    // The parameters, from 0, the method was passed that a call on the line is made on
    static List<Integer> receiverParameters(final ValueSources sources, final int line) {
        return Instructions.onLine(sources.node(), line).stream().map(sources::receiver).filter(Optional::isPresent)
                .map(found -> of(sources, found.get())).filter(Optional::isPresent).map(Optional::get).distinct()
                .collect(Collectors.toList());
    }

    // The parameters, from 0, a call on the line was passed: the null value where the frame the exception was thrown
    // at is the application's, the agent having left out the frame of the JDK's method it called, as Enum.valueOf
    static List<Integer> passedParameters(final ValueSources sources, final int line) {
        return Instructions.onLine(sources.node(), line).stream().filter(MethodInsnNode.class::isInstance)
                .flatMap(each -> arguments(sources, (MethodInsnNode) each).stream()).map(value -> of(sources, value))
                .filter(Optional::isPresent).map(Optional::get).distinct().collect(Collectors.toList());
    }

    private static List<SourceValue> arguments(final ValueSources sources, final MethodInsnNode call) {
        final Frame<SourceValue> frame = sources.frameOf(call);
        return frame == null ? Collections.emptyList()
                : IntStream.range(Instructions.firstArgument(frame, call.desc), frame.getStackSize())
                        .mapToObj(frame::getStack).collect(Collectors.toList());
    }

    // The parameter a value is, from 0, if the method was passed it and didn't make it
    static Optional<Integer> of(final ValueSources sources, final SourceValue value) {
        return value.insns.stream().map(made -> loaded(sources, made)).filter(at -> at >= 0).findFirst();
    }

    private static int loaded(final ValueSources sources, final AbstractInsnNode made) {
        final Frame<SourceValue> frame = sources.frameOf(made);
        if (frame == null) {
            return -1;
        }
        if (made.getOpcode() == Opcodes.CHECKCAST) {
            return of(sources, Instructions.top(frame)).orElse(-1);
        }
        return Instructions.isLoad(made) && frame.getLocal(((VarInsnNode) made).var).insns.isEmpty()
                ? Instructions.parameterAt(sources.node(), ((VarInsnNode) made).var) : -1;
    }

    // Whether a value is read from one of the method's parameters, through the casts and calls that read it, as
    // body.get("entity") is; not one read from a result set, nor from anything the method got itself
    static boolean readFrom(final ValueSources sources, final SourceValue value, final int steps) {
        return steps < MOST_STEPS && value.insns.stream().anyMatch(made -> madeFrom(sources, made, steps + 1));
    }

    private static boolean madeFrom(final ValueSources sources, final AbstractInsnNode made, final int steps) {
        final Frame<SourceValue> frame = sources.frameOf(made);
        if (frame == null) {
            return false;
        }
        if (made instanceof MethodInsnNode) {
            return calledOn(sources, (MethodInsnNode) made, steps);
        }
        if (Instructions.isLoad(made)) {
            return loaded(sources, (VarInsnNode) made, steps);
        }
        return made.getOpcode() == Opcodes.CHECKCAST && readFrom(sources, Instructions.top(frame), steps);
    }

    // A call on a value read from a parameter, or passed one, as a helper reading a field of the body by its name is;
    // never a row's
    private static boolean calledOn(final ValueSources sources, final MethodInsnNode call, final int steps) {
        final Frame<SourceValue> frame = sources.frameOf(call);
        final int first = Instructions.firstArgument(frame, call.desc);
        final int from = call.getOpcode() == Opcodes.INVOKESTATIC ? first : first - 1;
        return !ROWS.contains(call.owner) && IntStream.range(Math.max(0, from), frame.getStackSize())
                .anyMatch(at -> readFrom(sources, frame.getStack(at), steps));
    }

    private static boolean loaded(final ValueSources sources, final VarInsnNode load, final int steps) {
        final SourceValue local = sources.frameOf(load).getLocal(load.var);
        return local.insns.isEmpty() ? isBodyParameter(sources.node(), load.var)
                : local.insns.stream().map(sources::frameOf).filter(Objects::nonNull)
                        .anyMatch(store -> readFrom(sources, Instructions.top(store), steps));
    }

    // A parameter the method was passed, other than a row of a query's results
    private static boolean isBodyParameter(final MethodNode method, final int slot) {
        final int at = Instructions.parameterAt(method, slot);
        return at >= 0 && !ROWS.contains(Type.getArgumentTypes(method.desc)[at].getInternalName());
    }
}
