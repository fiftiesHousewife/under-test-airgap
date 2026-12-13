package io.github.fiftieshousewife.airgap.localstart.explore.validators;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.LookupSwitchInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.TableSwitchInsnNode;

// Where the instructions from one lead, following each jump that always jumps and taking no branch: to an error, which
// is a throw, a call that records one (add, reject or rejectValue, as a list of errors or Spring's Errors takes it),
// or a call that throws when the condition pushed just before it is false, as Guava's checkArgument does; to a
// return, as a check that passed; or to a branch or switch, which leaves it unknown
final class Walks {

    private static final int MOST_STEPS = 400;
    private static final List<String> RECORDS = Arrays.asList("add", "addError", "reject", "rejectValue");
    private final Predicate<MethodInsnNode> throwsOnFalse;

    Walks(final Predicate<MethodInsnNode> throwsOnFalse) {
        this.throwsOnFalse = throwsOnFalse;
    }

    Walked from(final AbstractInsnNode start) {
        AbstractInsnNode at = start;
        Integer pushed = null;
        for (int steps = 0; at != null && steps < MOST_STEPS; steps++) {
            final Optional<Walked> ended = ended(at, pushed);
            if (ended.isPresent()) {
                return ended.get();
            }
            pushed = isTruth(at) ? Integer.valueOf(at.getOpcode()) : pushed;
            at = next(at);
        }
        return Walked.unknown();
    }

    private Optional<Walked> ended(final AbstractInsnNode at, final Integer pushed) {
        if (at.getOpcode() == Opcodes.ATHROW) {
            return Optional.of(Walked.failed(at));
        }
        if (isReturn(at)) {
            return Optional.of(Walked.pass());
        }
        if (isBranch(at)) {
            return Optional.of(Walked.unknown());
        }
        return at instanceof MethodInsnNode ? called((MethodInsnNode) at, pushed) : Optional.empty();
    }

    private static AbstractInsnNode next(final AbstractInsnNode at) {
        return at.getOpcode() == Opcodes.GOTO ? ((JumpInsnNode) at).label : at.getNext();
    }

    private static boolean isReturn(final AbstractInsnNode at) {
        return at.getOpcode() >= Opcodes.IRETURN && at.getOpcode() <= Opcodes.RETURN;
    }

    private Optional<Walked> called(final MethodInsnNode call, final Integer pushed) {
        if (RECORDS.contains(call.name)) {
            return Optional.of(Walked.failed(call));
        }
        if (pushed == null || !throwsOnFalse.test(call)) {
            return Optional.empty();
        }
        return Optional.of(pushed == Opcodes.ICONST_0 ? Walked.failed(call) : Walked.pass());
    }

    private static boolean isBranch(final AbstractInsnNode at) {
        return at instanceof JumpInsnNode && at.getOpcode() != Opcodes.GOTO || at instanceof TableSwitchInsnNode
                || at instanceof LookupSwitchInsnNode;
    }

    private static boolean isTruth(final AbstractInsnNode at) {
        return at.getOpcode() == Opcodes.ICONST_0 || at.getOpcode() == Opcodes.ICONST_1;
    }
}
