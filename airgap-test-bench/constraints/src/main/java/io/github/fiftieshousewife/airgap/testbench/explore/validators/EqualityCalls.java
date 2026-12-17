package io.github.fiftieshousewife.airgap.testbench.explore.validators;

import java.util.Arrays;
import java.util.List;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.MethodInsnNode;

// A call that tests two values for equality, as a.equals(b) or Objects.equals(a, b): its result is the first value,
// through the call, holding the second as the value it was compared with
final class EqualityCalls {

    private static final List<String> EQUALITIES = Arrays.asList("equals", "equalsIgnoreCase");

    private EqualityCalls() {
    }

    // equals(x) called on a value, or a static equals(a, b), such as Objects.equals
    static boolean is(final MethodInsnNode call) {
        final int arguments = Type.getArgumentTypes(call.desc).length;
        final int expected = call.getOpcode() == Opcodes.INVOKESTATIC ? 2 : 1;
        return EQUALITIES.contains(call.name) && arguments == expected;
    }

    static Origin of(final Origins origins, final MethodInsnNode call, final int steps) {
        return origins.onStack(call, 1, steps)
                .through(call.name)
                .toBuilder()
                .against(origins.onStack(call, 0, steps))
                .build();
    }
}
