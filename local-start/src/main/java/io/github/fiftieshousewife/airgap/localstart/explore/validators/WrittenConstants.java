package io.github.fiftieshousewife.airgap.localstart.explore.validators;

import java.util.Optional;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.IntInsnNode;
import org.objectweb.asm.tree.LdcInsnNode;

// The constant an instruction pushes, as text: a small number, a byte or short, or a number or text from the constant
// pool; none for any other instruction, a class among them
final class WrittenConstants {

    private static final String[] SMALL = {"-1", "0", "1", "2", "3", "4", "5", "0", "1", "0", "1", "2", "0", "1"};

    private WrittenConstants() {
    }

    static Optional<String> of(final AbstractInsnNode instruction) {
        final int opcode = instruction.getOpcode();
        if (opcode >= Opcodes.ICONST_M1 && opcode <= Opcodes.DCONST_1) {
            return Optional.of(SMALL[opcode - Opcodes.ICONST_M1]);
        }
        if (instruction instanceof IntInsnNode) {
            return opcode == Opcodes.NEWARRAY ? Optional.empty()
                    : Optional.of(String.valueOf(((IntInsnNode) instruction).operand));
        }
        return pooled(instruction);
    }

    private static Optional<String> pooled(final AbstractInsnNode instruction) {
        return Optional.of(instruction).filter(LdcInsnNode.class::isInstance).map(ldc -> ((LdcInsnNode) ldc).cst)
                .filter(constant -> !(constant instanceof Type)).map(String::valueOf);
    }
}
