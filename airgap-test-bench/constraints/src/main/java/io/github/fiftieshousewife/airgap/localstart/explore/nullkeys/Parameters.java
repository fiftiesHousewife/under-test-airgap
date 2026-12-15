package io.github.fiftieshousewife.airgap.localstart.explore.nullkeys;

import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.VarInsnNode;
import org.objectweb.asm.tree.analysis.Frame;
import org.objectweb.asm.tree.analysis.SourceValue;

// The parameter a method was passed a value by, from 0, as a value it didn't make itself
final class Parameters {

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
}
