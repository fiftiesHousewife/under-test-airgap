package io.github.fiftieshousewife.airgap.testbench.explore.paths.bytecode;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import org.objectweb.asm.Opcodes;

// The arithmetic each opcode does, by the operator's name, and the opcodes that pass the value under them on unchanged
final class Operators {

    private static final String[] BY_FAMILY = {"+", "-", "*", "/", "%"};
    private static final Map<Integer, String> OTHERS = otherNames();

    private Operators() {
    }

    static Optional<String> of(final int opcode) {
        if (opcode >= Opcodes.IADD && opcode <= Opcodes.DREM) {
            return Optional.of(BY_FAMILY[(opcode - Opcodes.IADD) / 4]);
        }
        if (opcode >= Opcodes.IALOAD && opcode <= Opcodes.SALOAD) {
            return Optional.of("[]");
        }
        return Optional.ofNullable(OTHERS.get(opcode));
    }

    static boolean takesTwo(final int opcode) {
        return opcode != Opcodes.ARRAYLENGTH && !(opcode >= Opcodes.INEG && opcode <= Opcodes.DNEG);
    }

    static boolean passesOn(final int opcode) {
        return opcode == Opcodes.DUP || opcode == Opcodes.CHECKCAST || opcode >= Opcodes.I2L && opcode <= Opcodes.I2S;
    }

    private static Map<Integer, String> otherNames() {
        final Map<Integer, String> names = new HashMap<>();
        for (int each = Opcodes.INEG; each <= Opcodes.DNEG; each++) {
            names.put(each, "negated");
        }
        for (int each = Opcodes.LCMP; each <= Opcodes.DCMPG; each++) {
            names.put(each, "compare");
        }
        names.put(Opcodes.IAND, "&");
        names.put(Opcodes.IOR, "|");
        names.put(Opcodes.IXOR, "^");
        names.put(Opcodes.ARRAYLENGTH, "length");
        return names;
    }
}
