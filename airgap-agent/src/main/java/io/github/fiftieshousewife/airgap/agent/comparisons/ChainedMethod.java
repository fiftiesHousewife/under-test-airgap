package io.github.fiftieshousewife.airgap.agent.comparisons;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import net.bytebuddy.jar.asm.Label;
import net.bytebuddy.jar.asm.MethodVisitor;
import net.bytebuddy.jar.asm.Opcodes;
import net.bytebuddy.jar.asm.Type;
import net.bytebuddy.utility.OpenedClassReader;

// A method rewritten so it takes a place on its thread's call chain as it starts, with its number in the table, gives
// it up as it returns or throws, its body in a catch-all block that gives the place up and throws again, and marks
// each call it makes first, the calls numbered in the order the method's code holds them. A constructor's catch-all
// block starts once the constructor it calls first has returned, as no handler may cover the object unbuilt: one that
// throws before then leaves its place, which the chain drops as the request ends. The agent's probes are no calls
final class ChainedMethod extends MethodVisitor {

    private static final String CHAIN = Type.getInternalName(CallChain.class);
    private static final Set<String> PROBES = new HashSet<>(Arrays.asList(
            CHAIN, Type.getInternalName(Comparisons.class), Type.getInternalName(Entered.class)));
    private static final String THROWABLE = Type.getInternalName(Throwable.class);
    private final MethodCalls calls;
    private final Kinds kinds;
    private final int number = PlaceTable.method();
    private Label start;
    private boolean expandedFrames;
    private int unbuilt;
    private int line;

    ChainedMethod(final MethodVisitor next, final MethodCalls calls, final Kinds kinds) {
        super(OpenedClassReader.ASM_API, next);
        this.calls = calls;
        this.kinds = kinds;
    }

    // What the method is: a constructor or not, and whether its class keeps the frames a catch block needs
    static final class Kinds {

        private final boolean constructor;
        private final boolean framed;

        Kinds(final boolean constructor, final boolean framed) {
            this.constructor = constructor;
            this.framed = framed;
        }
    }

    @Override
    public void visitCode() {
        super.visitCode();
        pushed(number);
        super.visitMethodInsn(Opcodes.INVOKESTATIC, CHAIN, "entered", "(I)V", false);
        if (!kinds.constructor) {
            started();
        }
    }

    @Override
    public void visitLineNumber(final int number, final Label at) {
        line = number;
        super.visitLineNumber(number, at);
    }

    @Override
    public void visitFrame(final int type, final int locals, final Object[] local, final int stack,
            final Object[] stacked) {
        expandedFrames |= type == Opcodes.F_NEW;
        super.visitFrame(type, locals, local, stack, stacked);
    }

    @Override
    public void visitTypeInsn(final int opcode, final String type) {
        unbuilt += opcode == Opcodes.NEW ? 1 : 0;
        super.visitTypeInsn(opcode, type);
    }

    @Override
    public void visitMethodInsn(final int opcode, final String owner, final String name, final String descriptor,
            final boolean isInterface) {
        if (PROBES.contains(owner)) {
            super.visitMethodInsn(opcode, owner, name, descriptor, isInterface);
            return;
        }
        pushed(calls.called(line));
        super.visitMethodInsn(Opcodes.INVOKESTATIC, CHAIN, "calling", "(I)V", false);
        super.visitMethodInsn(opcode, owner, name, descriptor, isInterface);
        if (opcode == Opcodes.INVOKESPECIAL && "<init>".equals(name)) {
            built();
        }
    }

    @Override
    public void visitInsn(final int opcode) {
        if (opcode >= Opcodes.IRETURN && opcode <= Opcodes.RETURN) {
            super.visitMethodInsn(Opcodes.INVOKESTATIC, CHAIN, "left", "()V", false);
        }
        super.visitInsn(opcode);
    }

    @Override
    public void visitMaxs(final int maxStack, final int maxLocals) {
        if (start != null) {
            final Label end = new Label();
            final Label handler = new Label();
            super.visitLabel(end);
            super.visitTryCatchBlock(start, end, handler, null);
            super.visitLabel(handler);
            if (kinds.framed) {
                super.visitFrame(expandedFrames ? Opcodes.F_NEW : Opcodes.F_FULL, 0, new Object[0], 1,
                        new Object[] {THROWABLE});
            }
            super.visitMethodInsn(Opcodes.INVOKESTATIC, CHAIN, "left", "()V", false);
            super.visitInsn(Opcodes.ATHROW);
        }
        super.visitMaxs(maxStack + 1, maxLocals);
    }

    @Override
    public void visitEnd() {
        PlaceTable.written(Collections.singletonList(PlaceTable.method(number, calls)));
        super.visitEnd();
    }

    private void started() {
        start = new Label();
        super.visitLabel(start);
    }

    // A whole number on the stack, in the shortest instruction that holds it
    private void pushed(final int value) {
        if (value <= Byte.MAX_VALUE) {
            super.visitIntInsn(Opcodes.BIPUSH, value);
        } else if (value <= Short.MAX_VALUE) {
            super.visitIntInsn(Opcodes.SIPUSH, value);
        } else {
            super.visitLdcInsn(value);
        }
    }

    // After a constructor returned: one of an object the method made, or, in a constructor, the one it calls first
    private void built() {
        if (unbuilt > 0) {
            unbuilt--;
        } else if (kinds.constructor && start == null) {
            started();
        }
    }
}
