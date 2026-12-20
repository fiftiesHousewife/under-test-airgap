package io.github.fiftieshousewife.airgap.testbench.explore.paths.evaluate;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.CallOf;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Expression;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Made;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.StaticField;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.values.Value;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

// A call as a recipe for a method run (see MethodRuns): its calls, static fields and objects made with no arguments
// kept as they are, so a chain of calls on objects runs where they live, and every other part evaluated for the body.
// None when a part is undecided or can't be sent
final class Recipes {

    private static final List<Class<?>> JSON = Arrays.asList(String.class, Number.class, Boolean.class, Map.class,
            List.class);
    private final Evaluator evaluator;

    Recipes(final Evaluator evaluator) {
        this.evaluator = evaluator;
    }

    Optional<Map<String, Object>> of(final Expression expression) {
        if (expression instanceof CallOf) {
            return call((CallOf) expression);
        }
        if (expression instanceof StaticField) {
            return Optional.of(field((StaticField) expression));
        }
        if (expression instanceof Made && ((Made) expression).getFields().isEmpty()) {
            return Optional.of(Collections.singletonMap("new", ((Made) expression).getType()));
        }
        return leaf(evaluator.of(expression));
    }

    private Optional<Map<String, Object>> call(final CallOf call) {
        final Map<String, Object> recipe = new LinkedHashMap<>();
        recipe.put("call", call.getName());
        recipe.put("owner", call.getOwner());
        recipe.put("descriptor", call.getDescriptor());
        recipe.put("static", call.getReceiver() == null);
        if (call.getReceiver() != null) {
            final Optional<Map<String, Object>> receiver = of(call.getReceiver());
            if (!receiver.isPresent()) {
                return Optional.empty();
            }
            recipe.put("receiver", receiver.get());
        }
        return arguments(call.getArguments()).map(each -> {
            recipe.put("arguments", each);
            return recipe;
        });
    }

    private Optional<List<Object>> arguments(final List<Expression> arguments) {
        final List<Object> recipes = new ArrayList<>();
        for (final Expression each : arguments) {
            final Optional<Map<String, Object>> recipe = of(each);
            if (!recipe.isPresent()) {
                return Optional.empty();
            }
            recipes.add(recipe.get());
        }
        return Optional.of(recipes);
    }

    private static Map<String, Object> field(final StaticField field) {
        final Map<String, Object> recipe = new LinkedHashMap<>();
        recipe.put("field", field.getName());
        recipe.put("owner", field.getOwner());
        return recipe;
    }

    private static Optional<Map<String, Object>> leaf(final Value value) {
        if (!value.isDecided()) {
            return Optional.empty();
        }
        final Object held = value.held().orElse(null);
        if (held instanceof LocalDate) {
            return Optional.of(Collections.singletonMap("date", held.toString()));
        }
        return isJson(held) ? Optional.of(Collections.singletonMap("value", held)) : Optional.empty();
    }

    private static boolean isJson(final Object held) {
        return held == null || JSON.stream().anyMatch(type -> type.isInstance(held));
    }
}
