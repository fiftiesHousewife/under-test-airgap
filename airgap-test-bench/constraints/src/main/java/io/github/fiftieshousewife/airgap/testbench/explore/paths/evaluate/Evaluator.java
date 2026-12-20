package io.github.fiftieshousewife.airgap.testbench.explore.paths.evaluate;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Arithmetic;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.CallOf;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Concat;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Constant;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Expression;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.FieldOf;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.JsonItem;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.JsonKey;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.JsonRead;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Merged;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.ParsedJson;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.json.JsonRoots;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.kinds.RowRead;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.values.Thrown;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.values.Value;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

// An expression's value for one body: the body parsed from the request's text, its members and items read as a JSON
// library reads them, and constants, arithmetic, text and the JDK's own calls on them. A loop over the body's keys
// reads the key bound, if one is; the objects whose keys were wanted are kept, so each key can be tried
final class Evaluator {

    private final Object body;
    private final Optional<String> key;
    private final Context context;
    private final List<Object> keyed = new ArrayList<>();
    private final Map<Class<?>, Function<Expression, Value>> kinds = new HashMap<>();

    Evaluator(final Object body, final Context context, final Optional<String> key) {
        this.body = body;
        this.key = key;
        this.context = context;
        kinds.put(Constant.class, each -> Value.of(((Constant) each).getHeld()));
        kinds.put(ParsedJson.class, each -> ((ParsedJson) each).getText().readsParameters() ? Value.of(body)
                : Value.undecided());
        kinds.put(JsonRead.class, each -> read((JsonRead) each));
        kinds.put(JsonItem.class, each -> of(((JsonItem) each).getArray()).then(JsonKinds::firstItem));
        kinds.put(JsonKey.class, each -> keyOf((JsonKey) each));
        kinds.put(Arithmetic.class, each -> arithmetic((Arithmetic) each));
        kinds.put(Concat.class, each -> concatenated((Concat) each));
        kinds.put(Merged.class, each -> new Choices(this).of((Merged) each));
        kinds.put(CallOf.class, each -> called((CallOf) each));
        kinds.put(FieldOf.class, each -> of(((FieldOf) each).getReceiver()).then(row -> RowReads.member(row,
                ((FieldOf) each).getName())));
    }

    Value of(final Expression expression) {
        return expression == null ? Value.of(null)
                : kinds.getOrDefault(expression.getClass(), ignored -> Value.undecided()).apply(expression);
    }

    List<Object> getKeyed() {
        return keyed;
    }

    private Value read(final JsonRead read) {
        final Value object = JsonRoots.isRequest(read.getObject()) ? Value.of(body) : of(read.getObject());
        final Value name = of(read.getName());
        if (!object.isDecided() || !name.isDecided()) {
            return Value.undecided();
        }
        final Optional<Map<?, ?>> members = object.asObject();
        final Object member = name.held().orElse(null);
        if (read.isPresence()) {
            return Truth.of(members.map(each -> each.containsKey(member)).orElse(false));
        }
        return Value.of(members.map(each -> each.get(member)).orElse(null));
    }

    private Value keyOf(final JsonKey each) {
        if (key.isPresent()) {
            return Value.of(key.get());
        }
        of(each.getObject()).asObject().ifPresent(keyed::add);
        return Value.undecided();
    }

    private Value arithmetic(final Arithmetic arithmetic) {
        final Value right = arithmetic.getRight() == null ? null : of(arithmetic.getRight());
        return Arithmetics.of(arithmetic.getOperator(), of(arithmetic.getLeft()), right);
    }

    private Value concatenated(final Concat concat) {
        final StringBuilder text = new StringBuilder();
        int part = 0;
        for (final char each : concat.getRecipe().toCharArray()) {
            final Value value = each == Concat.PART ? partAt(concat, part++) : Value.of(each);
            if (!value.isDecided()) {
                return value;
            }
            text.append(value.held().orElse(null));
        }
        return Value.of(text.toString());
    }

    private Value partAt(final Concat concat, final int part) {
        return part < concat.getParts().size() ? of(concat.getParts().get(part)) : Value.undecided();
    }

    // A loop's next item: a key, if one is bound; the first of an array's items, if it has any
    private Value hasNext(final Expression loop) {
        if (loop instanceof JsonKey) {
            return key.isPresent() ? Truth.of(true) : of(loop);
        }
        if (loop instanceof JsonItem) {
            return of(((JsonItem) loop).getArray()).asArray()
                    .map(items -> Truth.of(!items.isEmpty()))
                    .orElse(Value.undecided());
        }
        return Value.undecided();
    }

    private Value called(final CallOf call) {
        if ("hasNext".equals(call.getName())) {
            return hasNext(call.getReceiver());
        }
        if (RowRead.kindOf(call).isPresent()) {
            return RowReads.read(call, of(call.getArguments().get(0)), context.getRows());
        }
        final Value receiver = receiverOf(call);
        if (receiver.held().filter(Row.class::isInstance).isPresent()) {
            return RowReads.member(receiver.held().get(), call.getName());
        }
        final List<Value> arguments = new ArrayList<>();
        call.getArguments().forEach(each -> arguments.add(of(each)));
        final Value jdk = JdkCalls.of(call.getName(), receiver, arguments);
        return jdk.isDecided() ? jdk : ran(call);
    }

    private Value receiverOf(final CallOf call) {
        return call.getReceiver() == null ? Value.of(null) : of(call.getReceiver());
    }

    // A call run on the application's class path: what it threw decides a path only if the request's values went in
    private Value ran(final CallOf call) {
        final Value answer = new Recipes(this).of(call)
                .map(recipe -> Answers.of(context.getRuns().run(recipe)))
                .orElse(Value.undecided());
        final boolean threw = answer.held().filter(Thrown.class::isInstance).isPresent();
        return threw && !call.readsParameters() ? Value.undecided() : answer;
    }

}
