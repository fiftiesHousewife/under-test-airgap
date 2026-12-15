package io.github.fiftieshousewife.airgap.localstart.explore.nullkeys;

import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.VarInsnNode;
import org.objectweb.asm.tree.analysis.Frame;
import org.objectweb.asm.tree.analysis.SourceValue;

// The calls whose returned value a value may be: itself a call's, or kept in a local, or cast, a few steps back
final class Makers {

    private static final int MOST_STEPS = 6;

    private Makers() {
    }

    static List<MethodInsnNode> of(final ValueSources sources, final SourceValue value) {
        return calls(sources, value, 0).distinct().collect(Collectors.toList());
    }

    private static Stream<MethodInsnNode> calls(final ValueSources sources, final SourceValue value,
            final int steps) {
        return steps > MOST_STEPS ? Stream.empty()
                : value.insns.stream().flatMap(made -> madeBy(sources, made, steps + 1));
    }

    private static Stream<MethodInsnNode> madeBy(final ValueSources sources, final AbstractInsnNode made,
            final int steps) {
        if (made instanceof MethodInsnNode) {
            return Stream.of((MethodInsnNode) made);
        }
        final Frame<SourceValue> frame = sources.frameOf(made);
        if (frame == null) {
            return Stream.empty();
        }
        if (made.getOpcode() == Opcodes.ALOAD) {
            return stored(sources, frame.getLocal(((VarInsnNode) made).var), steps);
        }
        return made.getOpcode() == Opcodes.CHECKCAST ? calls(sources, Instructions.top(frame), steps) : Stream.empty();
    }

    private static Stream<MethodInsnNode> stored(final ValueSources sources, final SourceValue local,
            final int steps) {
        return local.insns.isEmpty() ? Stream.empty() : local.insns.stream().map(sources::frameOf)
                .filter(Objects::nonNull).flatMap(store -> calls(sources, Instructions.top(store), steps))
                .collect(Collectors.toList()).stream();
    }
}
