package io.github.fiftieshousewife.airgap.agent.comparisons;

import java.util.HashMap;
import java.util.Map;
import net.bytebuddy.jar.asm.Opcodes;

// The relation a jump tests, by its opcode, and whether it held: a jump on two whole numbers, or on one and zero,
// tests eq, ne, lt, ge, gt or le; a null check tests null or nonnull, held when the value's sign against zero is as
// the relation's signs list it (0 for a null)
final class Relations {

    private static final String[] BY_OPCODE = {"eq", "ne", "lt", "ge", "gt", "le"};
    private static final String SIGNS = "-0+";
    private static final Map<String, String> HOLDING = new HashMap<>();

    static {
        HOLDING.put("eq", "0");
        HOLDING.put("ne", "-+");
        HOLDING.put("lt", "-");
        HOLDING.put("ge", "0+");
        HOLDING.put("gt", "+");
        HOLDING.put("le", "-0");
        HOLDING.put("null", "0");
        HOLDING.put("nonnull", "-+");
    }

    private Relations() {
    }

    static String of(final int opcode) {
        if (opcode == Opcodes.IFNULL || opcode == Opcodes.IFNONNULL) {
            return opcode == Opcodes.IFNULL ? "null" : "nonnull";
        }
        return BY_OPCODE[(opcode - Opcodes.IFEQ) % BY_OPCODE.length];
    }

    // Whether the relation held for a sign: below zero, zero or above, as the two values compared, or one against zero,
    // or 0 for a null and 1 for anything else
    static boolean holds(final String relation, final int sign) {
        final String holding = HOLDING.get(relation);
        return holding != null && holding.indexOf(SIGNS.charAt(Integer.signum(sign) + 1)) >= 0;
    }
}
