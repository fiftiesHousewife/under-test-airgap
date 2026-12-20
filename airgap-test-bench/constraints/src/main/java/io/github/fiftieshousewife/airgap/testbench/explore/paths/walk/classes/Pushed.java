package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes;

import static io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.OpcodeNames.between;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.ClassLiteral;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Const;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.IntInsnNode;
import org.objectweb.asm.tree.LdcInsnNode;

// The constant an instruction pushes, if it pushes one
public final class Pushed {

    private Pushed() {
    }

    public static Term constant(final AbstractInsnNode in) {
        final int op = in.getOpcode();
        if (between(op, Opcodes.ACONST_NULL, Opcodes.DCONST_1)) {
            return pushed(op);
        }
        if (in instanceof IntInsnNode && op != Opcodes.NEWARRAY) {
            return new Const(((IntInsnNode) in).operand);
        }
        return in instanceof LdcInsnNode ? loaded(((LdcInsnNode) in).cst) : null;
    }

    private static Term pushed(final int op) {
        if (op == Opcodes.ACONST_NULL) {
            return new Const(null);
        }
        if (op <= Opcodes.ICONST_5) {
            return new Const(op - Opcodes.ICONST_0);
        }
        return op <= Opcodes.LCONST_1 ? new Const((long) (op - Opcodes.LCONST_0)) : new Const("float-const");
    }

    private static Term loaded(final Object cst) {
        return new Const(cst instanceof Type ? new ClassLiteral(((Type) cst).getClassName()) : cst);
    }
}
