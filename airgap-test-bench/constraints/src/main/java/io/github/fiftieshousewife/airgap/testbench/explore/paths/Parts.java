package io.github.fiftieshousewife.airgap.testbench.explore.paths;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Arithmetic;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.CallOf;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Concat;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Expression;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.FieldOf;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.JsonItem;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.JsonKey;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.JsonRead;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Merged;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.ParsedJson;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/** Every expression inside an expression or a condition, the outer first. */
public final class Parts {

    private static final Map<Class<?>, Function<Expression, List<Expression>>> BY_KIND = kinds();

    private Parts() {
    }

    /**
     * @return each expression on either side of the condition, and inside them
     */
    public static List<Expression> of(final Condition condition) {
        final List<Expression> parts = new ArrayList<>();
        addAll(condition.getLeft(), parts);
        addAll(condition.getRight(), parts);
        return parts;
    }

    /**
     * @return the expression and each expression inside it
     */
    public static List<Expression> within(final Expression expression) {
        final List<Expression> parts = new ArrayList<>();
        addAll(expression, parts);
        return parts;
    }

    /**
     * @return the expressions directly inside the expression, the two sides of its merged branches' conditions among
     *     them
     */
    public static List<Expression> inside(final Expression expression) {
        return expression == null ? Collections.emptyList()
                : BY_KIND.getOrDefault(expression.getClass(), ignored -> Collections.emptyList()).apply(expression);
    }

    private static void addAll(final Expression expression, final List<Expression> parts) {
        if (expression == null) {
            return;
        }
        parts.add(expression);
        inside(expression).forEach(each -> addAll(each, parts));
    }

    private static Map<Class<?>, Function<Expression, List<Expression>>> kinds() {
        final Map<Class<?>, Function<Expression, List<Expression>>> kinds = new HashMap<>();
        kinds.put(Arithmetic.class, each -> Arrays.asList(((Arithmetic) each).getLeft(),
                ((Arithmetic) each).getRight()));
        kinds.put(CallOf.class, Parts::ofCall);
        kinds.put(Concat.class, each -> ((Concat) each).getParts());
        kinds.put(FieldOf.class, each -> Collections.singletonList(((FieldOf) each).getReceiver()));
        kinds.put(JsonItem.class, each -> Collections.singletonList(((JsonItem) each).getArray()));
        kinds.put(JsonKey.class, each -> Collections.singletonList(((JsonKey) each).getObject()));
        kinds.put(JsonRead.class, each -> Arrays.asList(((JsonRead) each).getObject(), ((JsonRead) each).getName()));
        kinds.put(Merged.class, Parts::ofMerged);
        kinds.put(ParsedJson.class, each -> Collections.singletonList(((ParsedJson) each).getText()));
        return kinds;
    }

    private static List<Expression> ofCall(final Expression expression) {
        final CallOf call = (CallOf) expression;
        final List<Expression> parts = new ArrayList<>(call.getArguments());
        parts.add(call.getReceiver());
        return parts;
    }

    private static List<Expression> ofMerged(final Expression expression) {
        final Merged merged = (Merged) expression;
        final List<Expression> parts = new ArrayList<>(merged.getValues());
        merged.getWhen().forEach(ways -> ways.forEach(way -> way.forEach(condition -> {
            parts.add(condition.getLeft());
            parts.add(condition.getRight());
        })));
        return parts;
    }
}
