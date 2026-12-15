package io.github.fiftieshousewife.airgap.agent.comparisons;

import net.bytebuddy.jar.asm.Opcodes;

// The instructions that push a constant, which leave what was read before them as the value compared
final class Constants {

    private Constants() {
    }

    static boolean isConstant(final int opcode) {
        return opcode >= Opcodes.ACONST_NULL && opcode <= Opcodes.DCONST_1;
    }
}
