package io.github.fiftieshousewife.airgap.testbench.explore.paths.kinds;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Condition;
import java.util.EnumMap;
import java.util.Map;

/**
 * Each condition's kind, from what its two sides read. A condition reads what its strongest side reads: a field
 * compared with a row's column is the row's state, and a field compared with a setting is the application's state.
 * A call that throws, run on the request's values, is a value the code computes.
 */
public final class ConditionKinds {

    private static final Map<Role, ConditionKind> BY_ROLE = byRole();

    private ConditionKinds() {
    }

    /**
     * @param condition a condition on the way to an error site
     * @return what it compares
     */
    public static ConditionKind of(final Condition condition) {
        final String operator = condition.getOperator();
        if ("throws".equals(operator)) {
            return ConditionKind.COMPUTED;
        }
        final Role left = Roles.of(condition.getLeft());
        final Role right = Roles.of(condition.getRight());
        final ConditionKind kind = BY_ROLE.get(left.and(right));
        if (kind != null) {
            return kind;
        }
        return "is not".equals(operator) ? ConditionKind.FIELD_TYPE : onFields(operator, left, right);
    }

    private static ConditionKind onFields(final String operator, final Role left, final Role right) {
        final Role weaker = left.compareTo(right) <= 0 ? left : right;
        if (weaker == Role.STATE) {
            return ConditionKind.APPLICATION_STATE;
        }
        if (weaker != Role.CONSTANT) {
            return ConditionKind.FIELD_FIELD;
        }
        return operator.endsWith("in") ? ConditionKind.FIELD_IN_SET : ConditionKind.FIELD_CONSTANT;
    }

    private static Map<Role, ConditionKind> byRole() {
        final Map<Role, ConditionKind> kinds = new EnumMap<>(Role.class);
        kinds.put(Role.CONSTANT, ConditionKind.APPLICATION_STATE);
        kinds.put(Role.STATE, ConditionKind.APPLICATION_STATE);
        kinds.put(Role.PRESENCE, ConditionKind.PRESENCE);
        kinds.put(Role.COMPUTED, ConditionKind.COMPUTED);
        kinds.put(Role.ROW, ConditionKind.ROW_EXISTS);
        kinds.put(Role.ROW_MEMBER, ConditionKind.ROW_STATE);
        kinds.put(Role.UNREAD, ConditionKind.UNREAD);
        return kinds;
    }
}
