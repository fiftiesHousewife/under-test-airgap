package io.github.fiftieshousewife.airgap.localstart.explore.validators;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;

// The ways a branch on one result fails: a comparison of two numbers, by compareTo or the JVM's own (a decimal's
// bounds, or a long's); a list's contains false, so the value must be one of the list's; a text's isEmpty or isBlank
// true, so it needs a character; and a whole number, such as a getter's or a length, tested against 0
final class TopComparisons {

    private static final int EQUAL = 0;
    private static final int NOT_EQUAL = 1;
    private static final List<Integer> COMPARES = Arrays.asList(Opcodes.LCMP, Opcodes.FCMPL, Opcodes.FCMPG,
            Opcodes.DCMPL, Opcodes.DCMPG);
    private static final List<String> EMPTY = Arrays.asList("isEmpty", "isBlank");
    private static final List<Integer> WHOLE = Arrays.asList(Type.INT, Type.LONG, Type.SHORT, Type.BYTE);

    private TopComparisons() {
    }

    static Optional<Failing> read(final Origins origins, final JumpInsnNode jump, final int relation) {
        final Optional<AbstractInsnNode> made = origins.source(jump, 0);
        if (made.isPresent() && COMPARES.contains(made.get().getOpcode())) {
            return Failings.compared(origins.onStack(made.get(), 1), origins.onStack(made.get(), 0),
                    new Relation(relation, made.get().getOpcode() != Opcodes.LCMP));
        }
        return made.filter(MethodInsnNode.class::isInstance)
                .flatMap(call -> called(origins, (MethodInsnNode) call, relation));
    }

    private static Optional<Failing> called(final Origins origins, final MethodInsnNode call, final int relation) {
        if ("compareTo".equals(call.name)) {
            return Failings.compared(origins.onStack(call, 1), origins.onStack(call, 0), new Relation(relation, true));
        }
        if ("contains".equals(call.name) || EMPTY.contains(call.name)) {
            return tested(origins, call, relation);
        }
        return WHOLE.contains(Type.getReturnType(call.desc).getSort())
                ? Failings.compared(origins.onStack(call.getNext(), 0), constant("0"), Relation.whole(relation))
                : Optional.empty();
    }

    // A list's contains false: the value must be one of the list's; a text's isEmpty true: it needs a character
    private static Optional<Failing> tested(final Origins origins, final MethodInsnNode call, final int relation) {
        if ("contains".equals(call.name)) {
            return relation == EQUAL ? Optional.of(Failing.builder().key(Failing.ALLOWED)
                    .bound(origins.onStack(call, 1)).value(origins.onStack(call, 0)).build()) : Optional.empty();
        }
        return relation == NOT_EQUAL ? Optional.of(Failing.builder().key("minLength").bound(constant("1"))
                .value(origins.onStack(call, 0)).build()) : Optional.empty();
    }

    private static Origin constant(final String text) {
        return Origin.builder().constant(text).build();
    }
}
