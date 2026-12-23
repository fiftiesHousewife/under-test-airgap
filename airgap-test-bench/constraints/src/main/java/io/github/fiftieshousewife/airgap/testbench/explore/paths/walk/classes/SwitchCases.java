package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.LabelNode;
import org.objectweb.asm.tree.LookupSwitchInsnNode;
import org.objectweb.asm.tree.TableSwitchInsnNode;

/**
 * The case values a switch takes to one of its targets, written as a condition's operator: "switch in 1,2" for the
 * cases that lead there, or "switch not in 0,3" for the default, which every other case leaves.
 */
public final class SwitchCases {

    private static final String IN = "switch in ";
    private static final String NOT_IN = "switch not in ";

    private SwitchCases() {
    }

    /**
     * @param in a table or lookup switch
     * @param target the index of the instruction it goes to
     * @return the operator for the cases that lead there
     */
    public static String operator(final AbstractInsnNode in, final int target, final InsnList code) {
        final List<Integer> keys = new ArrayList<>();
        final List<LabelNode> labels = new ArrayList<>();
        final LabelNode otherwise = cases(in, keys, labels);
        final boolean isDefault = code.indexOf(otherwise) == target;
        final String leading = IntStream.range(0, keys.size())
                .filter(i -> code.indexOf(labels.get(i)) == target != isDefault)
                .mapToObj(i -> String.valueOf(keys.get(i)))
                .collect(Collectors.joining(","));
        return (isDefault ? NOT_IN : IN) + leading;
    }

    /**
     * @return the operator for the cases a switch's operator leaves, "switch not in 1,2" for "switch in 1,2" and the
     *     other way round; none for an operator not of their form
     */
    public static Optional<String> negated(final String operator) {
        if (operator.startsWith(IN)) {
            return Optional.of(NOT_IN + operator.substring(IN.length()));
        }
        return operator.startsWith(NOT_IN) ? Optional.of(IN + operator.substring(NOT_IN.length())) : Optional.empty();
    }

    /** @return whether the value takes the cases the operator holds, or nothing if either is not of their form */
    public static Optional<Boolean> takes(final String operator, final Object value) {
        final boolean isDefault = operator.startsWith(NOT_IN);
        if (!(value instanceof Number) || !isDefault && !operator.startsWith(IN)) {
            return Optional.empty();
        }
        return Optional.of(isListed(operator.substring((isDefault ? NOT_IN : IN).length()), (Number) value)
                != isDefault);
    }

    private static boolean isListed(final String list, final Number value) {
        return !list.isEmpty() && Arrays.stream(list.split(","))
                .anyMatch(k -> Long.parseLong(k) == value.longValue());
    }

    private static LabelNode cases(final AbstractInsnNode in, final List<Integer> keys, final List<LabelNode> labels) {
        if (in instanceof TableSwitchInsnNode) {
            final TableSwitchInsnNode t = (TableSwitchInsnNode) in;
            IntStream.rangeClosed(t.min, t.max).forEach(keys::add);
            labels.addAll(t.labels);
            return t.dflt;
        }
        final LookupSwitchInsnNode l = (LookupSwitchInsnNode) in;
        keys.addAll(l.keys);
        labels.addAll(l.labels);
        return l.dflt;
    }
}
