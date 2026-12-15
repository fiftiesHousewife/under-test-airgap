package io.github.fiftieshousewife.airgap.localstart.explore.validators;

import io.github.fiftieshousewife.airgap.localstart.types.JavaTypes;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.IntInsnNode;
import org.objectweb.asm.tree.LdcInsnNode;

// The constant an instruction pushes, as text: a small number, a byte or short, or a number or text from the constant
// pool, or a decimal's ZERO, ONE or TEN; none for any other instruction, a class among them
final class WrittenConstants {

    private static final List<String> NUMBERS = Arrays.asList("integer", "number");
    private static final Map<String, String> NAMED = new HashMap<>();
    private static final String[] SMALL = {"-1", "0", "1", "2", "3", "4", "5", "0", "1", "0", "1", "2", "0", "1"};

    static {
        NAMED.put("ZERO", "0");
        NAMED.put("ONE", "1");
        NAMED.put("TEN", "10");
    }

    private WrittenConstants() {
    }

    static Optional<String> of(final AbstractInsnNode instruction) {
        final int opcode = instruction.getOpcode();
        if (opcode >= Opcodes.ICONST_M1 && opcode <= Opcodes.DCONST_1) {
            return Optional.of(SMALL[opcode - Opcodes.ICONST_M1]);
        }
        if (instruction instanceof IntInsnNode) {
            return pushed((IntInsnNode) instruction);
        }
        final Optional<String> pooled = pooled(instruction);
        return pooled.isPresent() ? pooled : numberField(instruction);
    }

    private static Optional<String> pushed(final IntInsnNode instruction) {
        return instruction.getOpcode() == Opcodes.NEWARRAY ? Optional.empty()
                : Optional.of(String.valueOf(instruction.operand));
    }

    // A decimal's or big integer's own constant, such as BigDecimal.ZERO
    private static Optional<String> numberField(final AbstractInsnNode instruction) {
        return Optional.of(instruction).filter(FieldInsnNode.class::isInstance).map(FieldInsnNode.class::cast)
                .filter(field -> field.getOpcode() == Opcodes.GETSTATIC && isNumber(field.owner))
                .map(field -> NAMED.get(field.name));
    }

    private static Optional<String> pooled(final AbstractInsnNode instruction) {
        return Optional.of(instruction).filter(LdcInsnNode.class::isInstance).map(ldc -> ((LdcInsnNode) ldc).cst)
                .filter(constant -> !(constant instanceof Type)).map(String::valueOf);
    }

    // Whether the class is a number's, as the types table holds it, as BigDecimal is, whose ZERO a check may use
    private static boolean isNumber(final String owner) {
        return JavaTypes.jsonOf(owner.replace('/', '.')).filter(NUMBERS::contains).isPresent();
    }
}
