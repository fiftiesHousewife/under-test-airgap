package io.github.fiftieshousewife.airgap.localstart.explore.validators;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.MethodNode;

// The ways the checks in one method fail (see Failing), one for each branch that leads to an error under a condition
// on the value checked: null, which makes it required; compared with a bound, which gives a limit, a length's when the
// value is a length; or a result a branch tests (see TopComparisons)
final class Failings {

    private Failings() {
    }

    static List<Failing> in(final Origins origins, final MethodNode method, final Walks walks) {
        final List<Failing> found = new ArrayList<>();
        for (final AbstractInsnNode each : method.instructions) {
            if (Jumps.isConditional(each)) {
                final JumpInsnNode jump = (JumpInsnNode) each;
                Jumps.failing(jump, walks).flatMap(failed -> read(origins, jump, failed)).ifPresent(found::add);
            }
        }
        return found;
    }

    // The value failing when it stands in the relation given to the bound
    static Optional<Failing> compared(final Origin value, final Origin bound, final Relation relation) {
        if (value.isBound() && !bound.isBound()) {
            return compared(bound, value, relation.mirrored());
        }
        return isComparable(value, bound) && relation.isOrdering() ? Optional.of(Failing.builder()
                .key(relation.key(value)).bound(bound).value(value).step(relation.step()).build()) : Optional.empty();
    }

    private static boolean isComparable(final Origin value, final Origin bound) {
        return !value.isBound() && bound.isBound();
    }

    private static Optional<Failing> read(final Origins origins, final JumpInsnNode jump, final Jumps.Failed failed) {
        return ofOpcode(origins, jump, failed.getOpcode())
                .map(failing -> failing.toBuilder().error(failed.getError()).build());
    }

    private static Optional<Failing> ofOpcode(final Origins origins, final JumpInsnNode jump, final int opcode) {
        if (opcode == Opcodes.IFNULL) {
            return required(origins.onStack(jump, 0));
        }
        if (opcode >= Opcodes.IF_ICMPEQ && opcode <= Opcodes.IF_ICMPLE) {
            return compared(origins.onStack(jump, 1), origins.onStack(jump, 0),
                    Relation.whole(opcode - Opcodes.IF_ICMPEQ));
        }
        return opcode <= Opcodes.IFLE ? TopComparisons.read(origins, jump, opcode - Opcodes.IFEQ) : Optional.empty();
    }

    private static Optional<Failing> required(final Origin value) {
        return value.isBound() ? Optional.empty()
                : Optional.of(Failing.builder().key(Failing.REQUIRED).value(value).build());
    }
}
