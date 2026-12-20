package io.github.fiftieshousewife.airgap.testbench.explore.paths.kinds;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.Parts;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.CallOf;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Constant;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Expression;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.FieldOf;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.JsonItem;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.JsonKey;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.JsonRead;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Lambda;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Merged;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Parameter;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.ParsedJson;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.StaticField;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Unknown;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.json.JsonRoots;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

// The role of an expression in a condition. A JDK call keeps its parts' role, so a field's trimmed length is still the
// field; another call on the request's values is computed; a field of the object a method is called on, slot 0, is
// the application's state, such as an injected service
final class Roles {

    private static final Set<String> EXISTENCE = new HashSet<>(Arrays.asList("isPresent", "isEmpty", "get",
            "orElseThrow"));
    private static final Map<Class<?>, Function<Expression, Role>> BY_KIND = kinds();

    private Roles() {
    }

    static Role of(final Expression expression) {
        return expression == null ? Role.CONSTANT
                : BY_KIND.getOrDefault(expression.getClass(), Roles::ofParts).apply(expression);
    }

    private static Map<Class<?>, Function<Expression, Role>> kinds() {
        final Map<Class<?>, Function<Expression, Role>> kinds = new HashMap<>();
        kinds.put(Constant.class, ignored -> Role.CONSTANT);
        kinds.put(StaticField.class, ignored -> Role.CONSTANT);
        kinds.put(Lambda.class, ignored -> Role.CONSTANT);
        kinds.put(Unknown.class, ignored -> Role.UNREAD);
        kinds.put(Parameter.class, ignored -> Role.REQUEST);
        kinds.put(JsonRead.class, each -> read((JsonRead) each));
        kinds.put(JsonItem.class, each -> json(each, Role.FIELD));
        kinds.put(JsonKey.class, each -> json(each, Role.FIELD));
        kinds.put(ParsedJson.class, each -> json(each, Role.FIELD));
        kinds.put(Merged.class, each -> strongest(((Merged) each).getValues()));
        kinds.put(FieldOf.class, each -> field((FieldOf) each));
        kinds.put(CallOf.class, each -> called((CallOf) each));
        return kinds;
    }

    // A read of the request's JSON is a field; one of something stronger, such as a row's JSON column, keeps that
    // A read from an object that stands for the request's body (see JsonRoots) is the body's field, whatever the
    // object was built from
    private static Role read(final JsonRead read) {
        final Role asField = read.isPresence() ? Role.PRESENCE : Role.FIELD;
        return JsonRoots.isRequest(read.getObject()) && read.getName() instanceof Constant ? asField
                : json(read, asField);
    }

    private static Role json(final Expression read, final Role asField) {
        final Role parts = ofParts(read);
        return parts.compareTo(Role.FIELD) > 0 ? parts : asField;
    }

    private static Role field(final FieldOf field) {
        final Expression receiver = field.getReceiver();
        if (receiver instanceof Parameter && ((Parameter) receiver).getSlot() == 0) {
            return Role.STATE;
        }
        final Role role = of(receiver);
        return role == Role.ROW ? Role.ROW_MEMBER : role;
    }

    private static Role called(final CallOf call) {
        if (RowRead.kindOf(call).isPresent()) {
            return Role.ROW;
        }
        final Role receiver = of(call.getReceiver());
        if (receiver == Role.ROW) {
            return EXISTENCE.contains(call.getName()) ? Role.ROW : Role.ROW_MEMBER;
        }
        return computed(call, receiver.and(strongest(call.getArguments())));
    }

    private static Role computed(final CallOf call, final Role parts) {
        if (parts.compareTo(Role.COMPUTED) > 0) {
            return parts == Role.ROW ? Role.ROW_MEMBER : parts;
        }
        if (call.getOwner().startsWith("java/")) {
            return parts;
        }
        return parts.compareTo(Role.STATE) <= 0 ? Role.STATE : Role.COMPUTED;
    }

    private static Role ofParts(final Expression expression) {
        return strongest(Parts.inside(expression));
    }

    private static Role strongest(final List<Expression> expressions) {
        return expressions.stream()
                .map(Roles::of)
                .reduce(Role.CONSTANT, Role::and);
    }
}
