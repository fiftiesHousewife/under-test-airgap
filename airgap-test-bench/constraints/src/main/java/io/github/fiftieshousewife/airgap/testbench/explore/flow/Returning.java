package io.github.fiftieshousewife.airgap.testbench.explore.flow;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.MethodNode;

// Each instruction's successors from which the method can return, where it has any; else all of them. An
// instruction can return when it is a return, or is not a throw and one of its successors can
final class Returning {

    private final List<Set<Integer>> successors;
    private final MethodNode method;
    private final BitSet returns = new BitSet();

    private Returning(final List<Set<Integer>> successors, final MethodNode method) {
        this.successors = successors;
        this.method = method;
    }

    static List<Set<Integer>> of(final List<Set<Integer>> successors, final MethodNode method) {
        return new Returning(successors, method).kept();
    }

    private List<Set<Integer>> kept() {
        grow();
        final List<Set<Integer>> kept = new ArrayList<>();
        for (final Set<Integer> next : successors) {
            final Set<Integer> returning = next.stream().filter(returns::get)
                    .collect(Collectors.toCollection(LinkedHashSet::new));
            kept.add(returning.isEmpty() ? next : returning);
        }
        return kept;
    }

    private void grow() {
        boolean grew = true;
        while (grew) {
            grew = growOnce();
        }
    }

    private boolean growOnce() {
        boolean grew = false;
        for (int each = successors.size() - 1; each >= 0; each--) {
            if (!returns.get(each) && canReturn(each)) {
                returns.set(each);
                grew = true;
            }
        }
        return grew;
    }

    private boolean canReturn(final int at) {
        final int opcode = method.instructions.get(at).getOpcode();
        if (opcode >= Opcodes.IRETURN && opcode <= Opcodes.RETURN) {
            return true;
        }
        return opcode != Opcodes.ATHROW && successors.get(at).stream().anyMatch(returns::get);
    }
}
