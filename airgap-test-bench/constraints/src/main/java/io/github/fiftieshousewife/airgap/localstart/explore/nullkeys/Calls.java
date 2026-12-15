package io.github.fiftieshousewife.airgap.localstart.explore.nullkeys;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.objectweb.asm.Handle;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.InvokeDynamicInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.analysis.Frame;
import org.objectweb.asm.tree.analysis.SourceValue;

// The arguments a line passes a method further up the frames: to a call of it by its name, or, for a lambda, to the
// instruction that makes it, whose arguments are the values the lambda captures, its first parameters
final class Calls {

    private Calls() {
    }

    static List<Argument> to(final ValueSources sources, final int line, final Callee callee) {
        final List<Argument> passed = new ArrayList<>();
        Instructions.onLine(sources.node(), line).stream().filter(each -> calls(each, callee.getMethod()))
                .forEach(each -> passed.addAll(arguments(sources, each, callee.getParameters())));
        return passed;
    }

    private static boolean calls(final AbstractInsnNode each, final String method) {
        if (each instanceof MethodInsnNode) {
            return ((MethodInsnNode) each).name.equals(method);
        }
        return each instanceof InvokeDynamicInsnNode && Arrays.stream(((InvokeDynamicInsnNode) each).bsmArgs)
                .anyMatch(made -> made instanceof Handle && ((Handle) made).getName().equals(method));
    }

    private static List<Argument> arguments(final ValueSources sources, final AbstractInsnNode call,
            final List<Integer> parameters) {
        final String descriptor = call instanceof MethodInsnNode ? ((MethodInsnNode) call).desc
                : ((InvokeDynamicInsnNode) call).desc;
        final Frame<SourceValue> frame = sources.frameOf(call);
        final Type[] types = Type.getArgumentTypes(descriptor);
        if (frame == null) {
            return new ArrayList<>();
        }
        final int first = Instructions.firstArgument(frame, descriptor);
        return IntStream.range(0, types.length).filter(at -> parameters.isEmpty() || parameters.contains(at))
                .mapToObj(at -> new Argument(frame.getStack(first + at), types[at])).collect(Collectors.toList());
    }
}
