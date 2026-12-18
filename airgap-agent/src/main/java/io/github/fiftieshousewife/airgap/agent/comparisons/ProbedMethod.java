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
    private static final int NOT_COMPARING = -1;
    private final String method;
    private final String descriptor;
    private final Reads reads = new Reads();
    private int line;
    private int comparisons;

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
        final int place = compares ? place(name, null) : NOT_COMPARING;
        if (compares) {
            probe(Opcodes.DUP2, place, Probe.OBJECTS);
        }
        super.visitMethodInsn(opcode, owner, name, descriptor, isInterface);
        called(place, name, descriptor);
    }

    // After a call: what it read, if it was a getter; and for a comparing call, a probe of its result
    private void called(final int place, final String name, final String descriptor) {
        final boolean isGetter = descriptor.startsWith("()") && !descriptor.endsWith("V");
        reads.read(isGetter ? name : null, descriptor.endsWith(")Z"));
        if (place != NOT_COMPARING) {
            probe(Opcodes.DUP, place, Probe.after(descriptor));
            reads.compared();
        }
    }

    @Override
    public void visitFieldInsn(final int opcode, final String owner, final String name, final String descriptor) {
        super.visitFieldInsn(opcode, owner, name, descriptor);
        final boolean read = opcode == Opcodes.GETFIELD || opcode == Opcodes.GETSTATIC;
        reads.read(read ? name : null, "Z".equals(descriptor));
    }

    @Override
    public void visitJumpInsn(final int opcode, final Label label) {
        final Jumps jump = Jumps.of(opcode, reads.lastIsBoolean());
        if (jump != null && !reads.lastIsCompared()) {
            probe(jump.copy(), place(jump.kind(opcode), Relations.of(opcode)), jump.probe());
        }
        super.visitJumpInsn(opcode, label);
        reads.other();
    }

    @Override
    public void visitInsn(final int opcode) {
        if (opcode == Opcodes.AALOAD) {
            probe(Opcodes.DUP2, place("index", null), Probe.INDEX);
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

    private int place(final String kind, final String relation) {
        return Places.add(new Place(new Site(method + ":" + line, comparisons++), new Compares(kind, relation),
                reads.name()));
    }

    private void probe(final int copy, final int place, final Probe probe) {
        super.visitInsn(copy);
        super.visitLdcInsn(place);
        super.visitMethodInsn(Opcodes.INVOKESTATIC, PROBES, probe.getMethod(), probe.getDescriptor(), false);
    }
}
