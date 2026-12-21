package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.exceptions;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Const;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Operation;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Param;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

// The types a repository's refused save is: DataIntegrityViolationException and its superclasses. Path reading writes
// a type check as an operation "instanceof" and the type's simple name, compared with 0
final class RefusalTypes {

    private static final List<String> TYPES = Arrays.asList(
            "org/springframework/dao/DataIntegrityViolationException",
            "org/springframework/dao/NonTransientDataAccessException",
            "org/springframework/dao/DataAccessException",
            "org/springframework/core/NestedRuntimeException",
            "java/lang/RuntimeException",
            "java/lang/Exception",
            "java/lang/Throwable");
    private static final Set<String> CHECKS = TYPES.stream()
            .map(t -> "instanceof " + t.substring(t.lastIndexOf('/') + 1))
            .collect(Collectors.toSet());
    private static final String INSTANCE_OF = "instanceof ";

    private RefusalTypes() {
    }

    static boolean catches(final String type) {
        return TYPES.contains(type);
    }

    // No condition checks a parameter holding the caught exception against a type in a way the refusal can't meet
    static boolean mayHold(final List<Condition> conditions, final Set<Integer> slots) {
        return conditions.stream().noneMatch(c -> contradicts(c, slots));
    }

    private static boolean contradicts(final Condition c, final Set<Integer> slots) {
        if (!isTypeCheckOf(c.getLeft(), slots) || !isZero(c.getRight())) {
            return false;
        }
        final boolean isOne = CHECKS.contains(((Operation) c.getLeft()).getOperator());
        return "==".equals(c.getOperator()) ? isOne : "!=".equals(c.getOperator()) && !isOne;
    }

    private static boolean isTypeCheckOf(final Term t, final Set<Integer> slots) {
        return t instanceof Operation && ((Operation) t).getOperator().startsWith(INSTANCE_OF)
                && ((Operation) t).getLeft() instanceof Param
                && slots.contains(((Param) ((Operation) t).getLeft()).getSlot());
    }

    private static boolean isZero(final Term t) {
        return t instanceof Const && ((Const) t).getValue() instanceof Number
                && ((Number) ((Const) t).getValue()).longValue() == 0;
    }
}
