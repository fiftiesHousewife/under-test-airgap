package io.github.fiftieshousewife.airgap.testbench.explore.paths;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Arithmetic;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.CallOf;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Constant;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Expression;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.FieldOf;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.JsonItem;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.JsonRead;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Merged;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Parameter;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.ParsedJson;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Unknown;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;
import java.util.stream.Collectors;

/**
 * An expression grown past a bound, cut down to it while keeping its outer shape: each part shares the room left,
 * and a part with too little becomes unknown. A merge of a body field with a long derivation still reads the field.
 * A merge too large with its branches' conditions keeps its values without them. A read of the request's JSON keeps
 * its chain of reads, and the JSON itself becomes the parameter it was parsed from. A value put into a caller's terms
 * keeps at most {@code MOST_SIZE} parts.
 */
public final class Pruned {

    public static final int MOST_SIZE = 150;
    private static final int LEAST_ROOM = 4;
    private static final Map<Class<?>, BiFunction<Expression, Integer, Expression>> BY_KIND = kinds();

    private Pruned() {
    }

    /**
     * @param expression an expression, or null
     * @return the expression cut down to {@value #MOST_SIZE} parts
     */
    public static Expression bounded(final Expression expression) {
        return of(expression, MOST_SIZE);
    }

    /**
     * @param room the most parts it may have
     * @return the expression, or a smaller one of the same shape with its deepest parts unknown
     */
    public static Expression of(final Expression expression, final int room) {
        if (expression == null || !Sizes.exceeds(expression, room)) {
            return expression;
        }
        if (room < LEAST_ROOM && !isJson(expression)) {
            return new Unknown("too large");
        }
        return BY_KIND.getOrDefault(expression.getClass(), (ignored, unused) -> new Unknown("too large"))
                .apply(expression, room - 1);
    }

    private static Map<Class<?>, BiFunction<Expression, Integer, Expression>> kinds() {
        final Map<Class<?>, BiFunction<Expression, Integer, Expression>> kinds = new HashMap<>();
        kinds.put(Merged.class, (each, room) -> merged((Merged) each, room));
        kinds.put(CallOf.class, (each, room) -> called((CallOf) each, room));
        kinds.put(FieldOf.class, (each, room) -> FieldOf.of(((FieldOf) each).getName(),
                of(((FieldOf) each).getReceiver(), room)));
        kinds.put(JsonItem.class, (each, room) -> new JsonItem(of(((JsonItem) each).getArray(), room)));
        kinds.put(JsonRead.class, (each, room) -> read((JsonRead) each, room));
        kinds.put(ParsedJson.class, (each, unused) -> parsed((ParsedJson) each));
        kinds.put(Arithmetic.class, (each, room) -> new Arithmetic(((Arithmetic) each).getOperator(),
                of(((Arithmetic) each).getLeft(), room / 2), of(((Arithmetic) each).getRight(), room / 2)));
        return kinds;
    }

    private static boolean isJson(final Expression expression) {
        return expression instanceof JsonRead || expression instanceof JsonItem || expression instanceof ParsedJson;
    }

    // A read by a constant name keeps the name and gives its object all the room, so the chain of reads down to the
    // request's JSON stays whole
    private static Expression read(final JsonRead read, final int room) {
        if (read.getName() instanceof Constant) {
            return new JsonRead(read.getName(), of(read.getObject(), room), read.isPresence());
        }
        return new JsonRead(of(read.getName(), room / 2), of(read.getObject(), room / 2), read.isPresence());
    }

    // The request's JSON keeps its place: what it was parsed from matters only as the parameter it reads, so a
    // large text, such as a command built round the request, becomes that parameter
    private static Expression parsed(final ParsedJson parsed) {
        return Parts.within(parsed.getText()).stream()
                .filter(Parameter.class::isInstance)
                .findFirst()
                .<Expression>map(ParsedJson::new)
                .orElseGet(() -> new Unknown("too large"));
    }

    private static Expression merged(final Merged merged, final int room) {
        final Merged held = new Merged(shared(merged.getValues(), room / 2), merged.getWhen());
        if (!Sizes.exceeds(held, room)) {
            return held;
        }
        return new Merged(shared(merged.getValues(), room));
    }

    private static Expression called(final CallOf call, final int room) {
        final int parts = call.getArguments().size() + (call.getReceiver() == null ? 0 : 1);
        final int share = parts == 0 ? 0 : room / parts;
        return call.toBuilder()
                .receiver(of(call.getReceiver(), share))
                .arguments(call.getArguments().stream().map(each -> of(each, share)).collect(Collectors.toList()))
                .build();
    }

    private static List<Expression> shared(final List<Expression> values, final int room) {
        final int share = values.isEmpty() ? 0 : room / values.size();
        return values.stream().map(each -> of(each, share)).collect(Collectors.toList());
    }
}
