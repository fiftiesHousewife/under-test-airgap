package io.github.fiftieshousewife.airgap.agent.comparisons;

import net.bytebuddy.jar.asm.Opcodes;

// The jumps a probe is put before, each with what it copies from the stack, the probe it calls and its kind: two
// whole numbers found equal or not (ints) or ordered (intOrder); a boolean a getter or field returned (branch); one
// whole number against zero, as after x % y or compareTo (zero); and an object against null (null)
enum Jumps {
    TWO_NUMBERS(Opcodes.DUP2, Probe.INTS),
    BOOLEAN(Opcodes.DUP, Probe.BRANCH),
    ONE_NUMBER(Opcodes.DUP, Probe.ZERO),
    NULL_CHECK(Opcodes.DUP, Probe.NULLS);

    private final int copied;
    private final Probe called;

    Jumps(final int copied, final Probe called) {
        this.copied = copied;
        this.called = called;
    }

    // The jump an opcode makes, the boolean branch only after a boolean was read; null for one that compares nothing,
    // as a GOTO
    static Jumps of(final int opcode, final boolean afterABoolean) {
        if (isBetween(opcode, Opcodes.IF_ICMPEQ, Opcodes.IF_ICMPLE)) {
            return TWO_NUMBERS;
        }
        if (isBetween(opcode, Opcodes.IFEQ, Opcodes.IFLE)) {
            return oneValue(opcode, afterABoolean);
        }
        return isBetween(opcode, Opcodes.IFNULL, Opcodes.IFNONNULL) ? NULL_CHECK : null;
    }

    private static Jumps oneValue(final int opcode, final boolean afterABoolean) {
        return afterABoolean && opcode <= Opcodes.IFNE ? BOOLEAN : ONE_NUMBER;
    }

    private static boolean isBetween(final int opcode, final int first, final int last) {
        return opcode >= first && opcode <= last;
    }

    int copy() {
        return copied;
    }

    Probe probe() {
        return called;
    }

    String kind(final int opcode) {
        if (this == TWO_NUMBERS) {
            return opcode <= Opcodes.IF_ICMPNE ? "ints" : "intOrder";
        }
        return this == NULL_CHECK ? "null" : called.getMethod();
    }
}
