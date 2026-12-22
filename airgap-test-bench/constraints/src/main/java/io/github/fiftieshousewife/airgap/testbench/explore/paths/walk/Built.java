package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk;

import static io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.OpcodeNames.between;
import static io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Terms.simple;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.OpcodeNames;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.Pushed;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Const;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Joined;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.LambdaOf;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Made;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Operation;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Param;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.StaticRead;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Unknown;
import org.objectweb.asm.Handle;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.IincInsnNode;
import org.objectweb.asm.tree.InvokeDynamicInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.TypeInsnNode;
import org.objectweb.asm.tree.VarInsnNode;
import org.objectweb.asm.tree.analysis.SourceValue;

// The term one instruction leaves on the stack
final class Built {

    private final MethodWalk w;

    Built(final MethodWalk w) {
        this.w = w;
    }

    Term build(final AbstractInsnNode in) {
        if (w.values.isTooDeep()) {
            return new Unknown("deep");
        }
        final int i = w.m.instructions.indexOf(in);
        if (!w.flow.isLive(i)) {
            return new Unknown("dead");
        }
        final Term constant = Pushed.constant(in);
        return constant != null ? constant : fromStack(in, i);
    }

    private Term fromStack(final AbstractInsnNode in, final int i) {
        if (in instanceof VarInsnNode) {
            return variable((VarInsnNode) in, i);
        }
        if (passesTop(in.getOpcode())) {
            return w.values.top(i, 0);
        }
        return in instanceof FieldInsnNode ? field(i, (FieldInsnNode) in) : invoked(in, i);
    }

    private static boolean passesTop(final int op) {
        return op == Opcodes.DUP || op == Opcodes.CHECKCAST;
    }

    private Term variable(final VarInsnNode in, final int i) {
        if (between(in.getOpcode(), Opcodes.ISTORE, Opcodes.ASTORE)) {
            return w.values.top(i, 0);
        }
        final SourceValue local = w.flow.frame(i).getLocal(in.var);
        return local.insns.isEmpty() ? new Param(in.var) : w.values.value(local);
    }

    private Term field(final int i, final FieldInsnNode fi) {
        if (fi.getOpcode() == Opcodes.GETFIELD) {
            final Term recv = w.values.top(i, 0);
            final Term known = w.fields.constantOf(recv, fi.name);
            return known != null ? known : w.fields.ownField(fi.name, recv);
        }
        final Object v = w.g.classes.constantValue(fi.owner, fi.name);
        return v != null ? new Const(v) : new StaticRead(fi.owner, fi.name);
    }

    private Term invoked(final AbstractInsnNode in, final int i) {
        if (in instanceof MethodInsnNode) {
            return w.calls.callExpr(i, (MethodInsnNode) in);
        }
        return in instanceof InvokeDynamicInsnNode ? dynamic(i, (InvokeDynamicInsnNode) in) : made(in, i);
    }

    private Term dynamic(final int i, final InvokeDynamicInsnNode indy) {
        if ("makeConcatWithConstants".equals(indy.bsm.getName())) {
            return new Joined(String.valueOf(indy.bsmArgs[0]), w.values.args(i, indy.desc));
        }
        if (indy.bsmArgs.length < 2 || !(indy.bsmArgs[1] instanceof Handle)) {
            return new Unknown("lambda");
        }
        final Handle h = (Handle) indy.bsmArgs[1];
        return LambdaOf.builder()
                .owner(h.getOwner())
                .name(h.getName())
                .descriptor(h.getDesc())
                .isStatic(h.getTag() == Opcodes.H_INVOKESTATIC)
                .captured(w.values.args(i, indy.desc))
                .build();
    }

    private Term made(final AbstractInsnNode in, final int i) {
        if (in instanceof IincInsnNode) {
            return incremented((IincInsnNode) in, i);
        }
        final int op = in.getOpcode();
        if (op == Opcodes.ANEWARRAY) {
            return w.contents.collection(new Made("[" + ((TypeInsnNode) in).desc, i), null);
        }
        if (op == Opcodes.NEW) {
            return w.contents.collection(new Made(((TypeInsnNode) in).desc, i), in);
        }
        if (op == Opcodes.INSTANCEOF) {
            return new Operation("instanceof " + simple(((TypeInsnNode) in).desc), w.values.top(i, 0), null);
        }
        return operation(i, op);
    }

    // A counter after its step: its value before, which a loop's counter takes from its first, plus the step
    private Term incremented(final IincInsnNode in, final int i) {
        return new Operation("iadd", w.values.value(w.flow.frame(i).getLocal(in.var)), new Const(in.incr));
    }

    private Term operation(final int i, final int op) {
        final String ofOne = ofOneValue(op);
        if (ofOne != null) {
            return new Operation(ofOne, w.values.top(i, 0), null);
        }
        if (between(op, Opcodes.IALOAD, Opcodes.SALOAD)) {
            return new Operation("[]", w.values.top(i, 1), w.values.top(i, 0));
        }
        if (between(op, Opcodes.LCMP, Opcodes.DCMPG)) {
            return new Operation("cmp", w.values.top(i, 1), w.values.top(i, 0));
        }
        return between(op, Opcodes.IADD, Opcodes.LXOR)
                ? new Operation(OpcodeNames.of(op), w.values.top(i, 1), w.values.top(i, 0))
                : new Unknown(OpcodeNames.of(op));
    }

    // A length, or a number converted to another type, which the judge makes as the JVM does
    private static String ofOneValue(final int op) {
        if (op == Opcodes.ARRAYLENGTH) {
            return "length";
        }
        return between(op, Opcodes.I2L, Opcodes.I2S) ? OpcodeNames.of(op) : null;
    }
}
