package io.github.fiftieshousewife.airgap.localstart.explore.validators;

import java.util.Optional;
import lombok.Value;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.JumpInsnNode;

// The condition under which a branch leads to an error: the branch's own when jumping leads to one, its opposite when
// going on does, or when jumping returns at once. None where neither way is known to end in an error
final class Jumps {

    private Jumps() {
    }

    @Value
    static class Failed {

        int opcode;
        AbstractInsnNode error;
    }

    static Optional<Failed> failing(final JumpInsnNode jump, final Walks walks) {
        final Walked jumped = walks.from(jump.label);
        if (jumped.is(Walked.Ending.ERROR)) {
            return Optional.of(new Failed(jump.getOpcode(), jumped.getError()));
        }
        final Walked went = walks.from(jump.getNext());
        if (went.is(Walked.Ending.ERROR)) {
            return Optional.of(new Failed(opposite(jump.getOpcode()), went.getError()));
        }
        return jumped.is(Walked.Ending.PASS) ? Optional.of(new Failed(opposite(jump.getOpcode()), null))
                : Optional.empty();
    }

    static boolean isConditional(final AbstractInsnNode at) {
        return at instanceof JumpInsnNode && at.getOpcode() != Opcodes.GOTO && at.getOpcode() != Opcodes.JSR;
    }

    // IFEQ and IFNE, and each pair after them up to IF_ACMPNE, are opposites, as are IFNULL and IFNONNULL
    static int opposite(final int opcode) {
        if (opcode >= Opcodes.IFNULL) {
            return opcode == Opcodes.IFNULL ? Opcodes.IFNONNULL : Opcodes.IFNULL;
        }
        return (opcode - Opcodes.IFEQ) % 2 == 0 ? opcode + 1 : opcode - 1;
    }
}
