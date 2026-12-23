package io.github.fiftieshousewife.airgap.agent.comparisons;

import io.github.fiftieshousewife.airgap.agentapi.comparisons.ComparisonOrder;
import java.util.ArrayList;
import java.util.List;
import net.bytebuddy.jar.asm.Handle;
import net.bytebuddy.jar.asm.Label;
import net.bytebuddy.jar.asm.MethodVisitor;
import net.bytebuddy.jar.asm.Opcodes;
import net.bytebuddy.jar.asm.Type;
import net.bytebuddy.utility.OpenedClassReader;

// A method rewritten so it first marks itself entered (see Entered), and each comparison first calls a probe of
// Comparisons with the values it compares: the probe copies them, so the stack the comparison meets is as it was, and
// the frames the class holds still hold. Which instructions are comparisons, and their numbers, ComparisonOrder decides
final class ProbedMethod extends MethodVisitor {

    private static final String PROBES = Type.getInternalName(Comparisons.class);
    private static final String ENTERED = Type.getInternalName(Entered.class);
    private static final int PROBE_STACK = 3;
    private final String method;
    private final String descriptor;
    private final ComparisonOrder order = new ComparisonOrder();
    private final List<String> table = new ArrayList<>();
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
        final String read = order.lastRead();
        final int number = opcode == Opcodes.INVOKESTATIC ? order.staticCall(owner, name, descriptor)
                : order.call(name, descriptor);
        final boolean compares = number != ComparisonOrder.NOT_COMPARED;
        final int place = compares ? place(number, new Compares(name, null), read) : number;
        if (compares) {
            probe(Opcodes.DUP2, place, Probe.OBJECTS);
        }
        super.visitMethodInsn(opcode, owner, name, descriptor, isInterface);
        if (compares) {
            probe(Opcodes.DUP, place, Probe.after(descriptor));
        }
    }

    @Override
    public void visitFieldInsn(final int opcode, final String owner, final String name, final String descriptor) {
        super.visitFieldInsn(opcode, owner, name, descriptor);
        order.field(opcode, name, descriptor);
    }

    @Override
    public void visitJumpInsn(final int opcode, final Label label) {
        final Jumps jump = Jumps.of(opcode, order.lastIsBoolean());
        final String read = order.lastRead();
        final int number = order.jump(opcode);
        if (number != ComparisonOrder.NOT_COMPARED) {
            probe(jump.copy(), place(number, new Compares(jump.kind(opcode), Relations.of(opcode)), read),
                    jump.probe());
        }
        super.visitJumpInsn(opcode, label);
    }

    @Override
    public void visitInsn(final int opcode) {
        final String read = order.lastRead();
        final int number = order.instruction(opcode);
        if (number != ComparisonOrder.NOT_COMPARED) {
            probe(Opcodes.DUP2, place(number, new Compares("index", null), read), Probe.INDEX);
        }
        super.visitInsn(opcode);
    }

    @Override
    public void visitVarInsn(final int opcode, final int variable) {
        super.visitVarInsn(opcode, variable);
        order.other();
    }

    @Override
    public void visitTypeInsn(final int opcode, final String type) {
        super.visitTypeInsn(opcode, type);
        order.type(opcode);
    }

    @Override
    public void visitInvokeDynamicInsn(final String name, final String descriptor, final Handle bootstrap,
            final Object... arguments) {
        super.visitInvokeDynamicInsn(name, descriptor, bootstrap, arguments);
        order.other();
    }

    @Override
    public void visitMaxs(final int maxStack, final int maxLocals) {
        super.visitMaxs(maxStack + PROBE_STACK, maxLocals);
    }

    @Override
    public void visitEnd() {
        PlaceTable.written(table);
        super.visitEnd();
    }

    private int place(final int number, final Compares compares, final String read) {
        final Place place = new Place(new Site(method + ":" + line, number), compares, read);
        final int at = Places.add(place);
        table.add(PlaceTable.place(at, place));
        return at;
    }

    private void probe(final int copy, final int place, final Probe probe) {
        super.visitInsn(copy);
        super.visitLdcInsn(place);
        super.visitMethodInsn(Opcodes.INVOKESTATIC, PROBES, probe.getMethod(), probe.getDescriptor(), false);
    }
}
