package io.github.fiftieshousewife.airgap.testbench.explore.comparisons;

import io.github.fiftieshousewife.airgap.agentapi.comparisons.ComparisonOrder;
import java.util.HashMap;
import java.util.Map;
import org.objectweb.asm.Handle;
import org.objectweb.asm.Label;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.MethodNode;

// Each jump of a method by its instruction's index, with the number the agent gives the comparison that decides it,
// counted by the same ComparisonOrder: the jump's own, or, for a jump on a comparing call's result, the call's
final class GateNumbers extends MethodVisitor {

    private final ComparisonOrder order = new ComparisonOrder();
    private int number;
    private int lastCall = ComparisonOrder.NOT_COMPARED;

    private GateNumbers() {
        super(Opcodes.ASM9);
    }

    static Map<Integer, Integer> of(final MethodNode method) {
        final GateNumbers counting = new GateNumbers();
        final Map<Integer, Integer> numbers = new HashMap<>();
        for (int i = 0; i < method.instructions.size(); i++) {
            counting.number = ComparisonOrder.NOT_COMPARED;
            method.instructions.get(i).accept(counting);
            if (counting.number != ComparisonOrder.NOT_COMPARED) {
                numbers.put(i, counting.number);
            }
        }
        return numbers;
    }

    @Override
    public void visitJumpInsn(final int opcode, final Label label) {
        final boolean onCall = order.lastIsCompared();
        final int own = order.jump(opcode);
        number = onCall ? lastCall : own;
    }

    @Override
    public void visitMethodInsn(final int opcode, final String owner, final String name, final String descriptor,
            final boolean isInterface) {
        lastCall = opcode == Opcodes.INVOKESTATIC ? order.staticCall(owner, name, descriptor)
                : order.call(name, descriptor);
    }

    @Override
    public void visitFieldInsn(final int opcode, final String owner, final String name, final String descriptor) {
        order.field(opcode, name, descriptor);
    }

    @Override
    public void visitInsn(final int opcode) {
        order.instruction(opcode);
    }

    @Override
    public void visitVarInsn(final int opcode, final int variable) {
        order.other();
    }

    @Override
    public void visitTypeInsn(final int opcode, final String type) {
        order.type(opcode);
    }

    @Override
    public void visitInvokeDynamicInsn(final String name, final String descriptor, final Handle bootstrap,
            final Object... arguments) {
        order.other();
    }
}
