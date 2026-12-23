package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.objects;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.ClassIndex;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.Flow;
import java.util.Collections;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.analysis.AnalyzerException;

// Whether each application method a call may run only reads the object given it as one argument, as ObjectUses judges
// in the method itself: the method the call names and, unless it can't be overridden, every method of the application
// with its name and descriptor, as one of them may override it. A method the application doesn't declare, or calls
// too deep, may change it
final class ParameterUses {

    private static final int DEEPEST = 3;
    private final ClassIndex classes;
    private final int calls;

    ParameterUses(final ClassIndex classes, final int calls) {
        this.classes = classes;
        this.calls = calls;
    }

    boolean onlyRead(final MethodInsnNode call, final int position) {
        final MethodNode named = classes.method(call.owner, call.name, call.desc);
        if (calls >= DEEPEST || ClassIndex.isOpaque(named)) {
            return false;
        }
        final int slot = slotOf(call, position);
        return onlyReads(call.owner, named, slot) && (isFixed(call, named) || overrides(call)
                .allMatch(c -> onlyReads(c.name, method(c, call), slot)));
    }

    // A call that runs only the method it names: a static, private, final or constructor call, or a final class's
    private boolean isFixed(final MethodInsnNode call, final MethodNode named) {
        final boolean direct = call.getOpcode() == Opcodes.INVOKESTATIC || call.getOpcode() == Opcodes.INVOKESPECIAL;
        final boolean sealed = (named.access & (Opcodes.ACC_PRIVATE | Opcodes.ACC_FINAL)) != 0;
        return direct || sealed || isFinal(call.owner);
    }

    private boolean isFinal(final String owner) {
        final ClassNode c = classes.node(owner);
        return c != null && (c.access & Opcodes.ACC_FINAL) != 0;
    }

    private Stream<ClassNode> overrides(final MethodInsnNode call) {
        return classes.names()
                .stream()
                .filter(n -> !n.equals(call.owner) && classes.mentions(n, call.name))
                .map(classes::node)
                .filter(c -> c != null && method(c, call) != null);
    }

    private static MethodNode method(final ClassNode c, final MethodInsnNode call) {
        return c.methods.stream()
                .filter(m -> m.name.equals(call.name) && m.desc.equals(call.desc))
                .findFirst()
                .orElse(null);
    }

    private boolean onlyReads(final String owner, final MethodNode callee, final int slot) {
        if (ClassIndex.isOpaque(callee)) {
            return false;
        }
        final Flow inside = new Flow(callee);
        try {
            inside.analyse(owner, false);
        } catch (AnalyzerException unread) {
            return false;
        }
        final ObjectUses uses = new ObjectUses(inside, new ParameterUses(classes, calls + 1));
        return !uses.changes(uses.loadsOf(slot), Collections.emptySet());
    }

    private static int slotOf(final MethodInsnNode call, final int position) {
        final Type[] types = Type.getArgumentTypes(call.desc);
        final int first = call.getOpcode() == Opcodes.INVOKESTATIC ? 0 : 1;
        return first + IntStream.range(0, position).map(k -> types[k].getSize()).sum();
    }
}
