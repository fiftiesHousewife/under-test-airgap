package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.objects;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.Flow;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.stream.IntStream;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.VarInsnNode;
import org.objectweb.asm.tree.analysis.Frame;
import org.objectweb.asm.tree.analysis.SourceValue;

// One search back for the instructions a value is made from: through copies, locals, and calls returning an object,
// which may return their receiver or an argument or wrap one. Each instruction is followed once, so a value that loops
// back through a local adds nothing new; past the most steps followed, a value is made from UNKNOWN
final class Origins {

    static final int UNKNOWN = -1;
    private static final int MOST_STEPS = 200;
    private final Flow flow;
    private final Set<AbstractInsnNode> seen = new HashSet<>();
    private int steps;

    Origins(final Flow flow) {
        this.flow = flow;
    }

    Set<Integer> of(final SourceValue v) {
        final Set<Integer> out = new HashSet<>();
        if (steps++ > MOST_STEPS) {
            out.add(UNKNOWN);
            return out;
        }
        StackCopies.original(flow, v)
                .insns
                .stream()
                .filter(seen::add)
                .forEach(in -> out.addAll(ofInstruction(in)));
        return out;
    }

    // What the load at the instruction is made from
    Set<Integer> ofLoad(final int i) {
        return ofInstruction(flow.method().instructions.get(i));
    }

    static SourceValue top(final Flow flow, final int i, final int below) {
        final Frame<SourceValue> f = flow.frame(i);
        return f.getStack(f.getStackSize() - 1 - below);
    }

    private Set<Integer> ofInstruction(final AbstractInsnNode in) {
        final int i = flow.method().instructions.indexOf(in);
        if (in.getOpcode() == Opcodes.ASTORE) {
            return of(top(flow, i, 0));
        }
        if (in.getOpcode() == Opcodes.ALOAD) {
            final SourceValue local = flow.frame(i).getLocal(((VarInsnNode) in).var);
            return local.insns.isEmpty() ? Collections.singleton(i) : of(local);
        }
        return in instanceof MethodInsnNode ? ofCall(i, (MethodInsnNode) in) : Collections.singleton(i);
    }

    private Set<Integer> ofCall(final int i, final MethodInsnNode call) {
        final Set<Integer> out = new HashSet<>(Collections.singleton(i));
        final int sort = Type.getReturnType(call.desc).getSort();
        if (sort == Type.OBJECT || sort == Type.ARRAY) {
            final int operands = Type.getArgumentTypes(call.desc).length
                    + (call.getOpcode() == Opcodes.INVOKESTATIC ? 0 : 1);
            IntStream.range(0, operands).forEach(d -> out.addAll(of(top(flow, i, d))));
        }
        return out;
    }
}
