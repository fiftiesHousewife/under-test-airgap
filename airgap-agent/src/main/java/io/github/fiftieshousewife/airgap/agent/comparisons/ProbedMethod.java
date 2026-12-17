package io.github.fiftieshousewife.airgap.agent.comparisons;

import net.bytebuddy.jar.asm.Handle;
import net.bytebuddy.jar.asm.Label;
import net.bytebuddy.jar.asm.MethodVisitor;
import net.bytebuddy.jar.asm.Opcodes;
import net.bytebuddy.jar.asm.Type;
import net.bytebuddy.utility.OpenedClassReader;

// A method rewritten so it first marks itself entered (see Entered), and each comparison first calls a probe of
// Comparisons with the values it compares: the probe copies them, so the stack the comparison meets is as it was, and
// the frames the class holds still hold
final class ProbedMethod extends MethodVisitor {

    private static final String PROBES = Type.getInternalName(Comparisons.class);
    private static final String ENTERED = Type.getInternalName(Entered.class);
    private static final int PROBE_STACK = 3;
    private final String method;
    private final String descriptor;
    private final Reads reads = new Reads();
    private int line;

    ProbedMethod(final MethodVisitor next, final String method, final String descriptor) {
        super(OpenedClassReader.ASM_API, next);
        this.method = method;
        this.descriptor = descriptor;
    }

    // The method's first instruction marks it entered for the request being served
    @Override
    public void visitCode() {
        super.visitCode();
        super.visitLdcInsn(MethodNames.add(method + descriptor));
        super.visitMethodInsn(Opcodes.INVOKESTATIC, ENTERED, "method", "(I)V", false);
    }

    @Override
    public void visitLineNumber(final int number, final Label start) {
        line = number;
        super.visitLineNumber(number, start);
    }

    @Override
    public void visitMethodInsn(final int opcode, final String owner, final String name, final String descriptor,
            final boolean isInterface) {
        final boolean compares = opcode == Opcodes.INVOKESTATIC ? CompareCalls.comparesStatic(owner, name)
                : CompareCalls.compares(name, descriptor);
        if (compares) {
            probe(Opcodes.DUP2, name, Probe.OBJECTS);
        }
        super.visitMethodInsn(opcode, owner, name, descriptor, isInterface);
        final boolean read = descriptor.startsWith("()") && !descriptor.endsWith("V");
        reads.read(read ? name : null, descriptor.endsWith(")Z"));
    }

    @Override
    public void visitFieldInsn(final int opcode, final String owner, final String name, final String descriptor) {
        super.visitFieldInsn(opcode, owner, name, descriptor);
        final boolean read = opcode == Opcodes.GETFIELD || opcode == Opcodes.GETSTATIC;
        reads.read(read ? name : null, "Z".equals(descriptor));
    }

    @Override
    public void visitJumpInsn(final int opcode, final Label label) {
        if (opcode >= Opcodes.IF_ICMPEQ && opcode <= Opcodes.IF_ICMPLE) {
            probe(Opcodes.DUP2, opcode <= Opcodes.IF_ICMPNE ? "ints" : "intOrder", Probe.INTS);
        } else if (isBranchOnABoolean(opcode)) {
            probe(Opcodes.DUP, "branch", Probe.BRANCH);
        }
        super.visitJumpInsn(opcode, label);
        reads.other();
    }

    @Override
    public void visitInsn(final int opcode) {
        if (opcode == Opcodes.AALOAD) {
            probe(Opcodes.DUP2, "index", Probe.INDEX);
        }
        super.visitInsn(opcode);
        if (!Constants.isConstant(opcode)) {
            reads.other();
        }
    }

    @Override
    public void visitVarInsn(final int opcode, final int variable) {
        super.visitVarInsn(opcode, variable);
        reads.other();
    }

    @Override
    public void visitTypeInsn(final int opcode, final String type) {
        super.visitTypeInsn(opcode, type);
        if (opcode != Opcodes.CHECKCAST) {
            reads.other();
        }
    }

    @Override
    public void visitInvokeDynamicInsn(final String name, final String descriptor, final Handle bootstrap,
            final Object... arguments) {
        super.visitInvokeDynamicInsn(name, descriptor, bootstrap, arguments);
        reads.other();
    }

    @Override
    public void visitMaxs(final int maxStack, final int maxLocals) {
        super.visitMaxs(maxStack + PROBE_STACK, maxLocals);
    }

    private boolean isBranchOnABoolean(final int opcode) {
        return (opcode == Opcodes.IFEQ || opcode == Opcodes.IFNE) && reads.lastIsBoolean();
    }

    private void probe(final int copy, final String kind, final Probe probe) {
        super.visitInsn(copy);
        super.visitLdcInsn(Places.add(new Place(method + ":" + line, kind, reads.name())));
        super.visitMethodInsn(Opcodes.INVOKESTATIC, PROBES, probe.getMethod(), probe.getDescriptor(), false);
    }
}
