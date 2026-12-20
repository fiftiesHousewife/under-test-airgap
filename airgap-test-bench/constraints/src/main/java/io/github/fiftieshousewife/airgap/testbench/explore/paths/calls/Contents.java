package io.github.fiftieshousewife.airgap.testbench.explore.paths.calls;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.bytecode.MethodConditions;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.CallOf;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Constant;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Expression;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Made;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;

// The contents of an array or a collection a method made from constants, as a constant list: what was stored in the
// array, added to the collection or given to its constructor, through Arrays.asList, List.of and Set.of. A set of
// the names an endpoint allows, made in a static initialiser, is read so
final class Contents {

    private static final Set<String> ADDS = new HashSet<>(Arrays.asList("add", "addAll", "<init>"));
    private static final Set<String> LISTS = new HashSet<>(Arrays.asList("asList", "of", "copyOf"));
    private final MethodConditions conditions;

    Contents(final MethodConditions conditions) {
        this.conditions = conditions;
    }

    Optional<Expression> of(final Expression value) {
        final List<Object> items = new ArrayList<>();
        return itemsOf(value, items) && !items.isEmpty() ? Optional.of(new Constant(items)) : Optional.empty();
    }

    private boolean itemsOf(final Expression value, final List<Object> items) {
        if (value instanceof Constant && ((Constant) value).getHeld() instanceof List) {
            items.addAll((List<?>) ((Constant) value).getHeld());
            return true;
        }
        if (value instanceof CallOf) {
            return listed((CallOf) value, items);
        }
        return value instanceof Made && madeItems((Made) value, items);
    }

    private boolean listed(final CallOf call, final List<Object> items) {
        return LISTS.contains(call.getName()) && call.getArguments().stream().allMatch(each -> itemOf(each, items));
    }

    private static boolean isCollection(final Made made) {
        return made.getType().endsWith("[]") || made.getType().startsWith("java/util/");
    }

    private boolean itemOf(final Expression value, final List<Object> items) {
        if (value instanceof Constant && !(((Constant) value).getHeld() instanceof List)) {
            items.add(((Constant) value).getHeld());
            return true;
        }
        return itemsOf(value, items);
    }

    private boolean madeItems(final Made made, final List<Object> items) {
        if (!isCollection(made)) {
            return false;
        }
        for (int at = 0; at < conditions.getMethod().instructions.size(); at++) {
            final AbstractInsnNode each = conditions.getMethod().instructions.get(at);
            if (addsTo(each, at, made) && !itemsAdded(each, at, items)) {
                return false;
            }
        }
        return true;
    }

    private boolean addsTo(final AbstractInsnNode each, final int at, final Made made) {
        if (each.getOpcode() == Opcodes.AASTORE) {
            return made.equals(conditions.getExpressions().onStack(at, 2));
        }
        return each instanceof MethodInsnNode && ADDS.contains(((MethodInsnNode) each).name)
                && made.equals(Actuals.at(conditions, (MethodInsnNode) each, at).getReceiver());
    }

    private boolean itemsAdded(final AbstractInsnNode each, final int at, final List<Object> items) {
        final List<Expression> added = each.getOpcode() == Opcodes.AASTORE
                ? Collections.singletonList(conditions.getExpressions().onStack(at, 0))
                : Actuals.at(conditions, (MethodInsnNode) each, at).getArguments();
        return added.stream().allMatch(item -> itemOf(item, items));
    }
}
