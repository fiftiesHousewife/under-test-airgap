package io.github.fiftieshousewife.airgap.testbench.explore.paths.evaluate;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.values.Value;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.IntPredicate;

// The JDK's own methods a condition commonly calls, by their meaning: equals, emptiness, sizes, membership and a
// text's case. Any other call is undecided here; the application's own methods are run on its class path instead
final class JdkCalls {

    private static final Map<String, BiFunction<Object, List<Value>, Value>> BY_NAME = calls();

    private JdkCalls() {
    }

    // orElseThrow's argument makes the exception thrown when the optional is empty, which a path of its own holds
    static Value of(final String name, final Value receiver, final List<Value> arguments) {
        final BiFunction<Object, List<Value>, Value> call = BY_NAME.get(name);
        final boolean argumentsDecided = "orElseThrow".equals(name) || arguments.stream().allMatch(Value::isDecided);
        if (call == null || !receiver.isDecided() || !argumentsDecided) {
            return Value.undecided();
        }
        return call.apply(receiver.held().orElse(null), arguments);
    }

    private static Map<String, BiFunction<Object, List<Value>, Value>> calls() {
        final Map<String, BiFunction<Object, List<Value>, Value>> calls = new HashMap<>();
        calls.put("equals", JdkCalls::equalTo);
        calls.put("isEmpty", onReceiver(JdkCalls::isEmpty));
        calls.put("length", onReceiver(receiver -> receiver instanceof String
                ? Optional.of(((String) receiver).length()) : Optional.empty()));
        calls.put("size", onReceiver(JdkCalls::size));
        calls.put("contains", JdkCalls::contains);
        calls.put("trim", text(String::trim));
        calls.put("toLowerCase", text(each -> each.toLowerCase(Locale.ROOT)));
        calls.put("toUpperCase", text(each -> each.toUpperCase(Locale.ROOT)));
        calls.put("isBefore", compared(order -> order < 0));
        calls.put("isAfter", compared(order -> order > 0));
        calls.put("isEqual", compared(order -> order == 0));
        calls.put("isPresent", onReceiver(receiver -> present(receiver).map(found -> found ? 1 : 0)));
        calls.put("orElseThrow", (receiver, ignored) -> inner(receiver));
        calls.put("get", JdkCalls::got);
        return calls;
    }

    // A comparison of two dates, or of any two values of one comparable type
    private static BiFunction<Object, List<Value>, Value> compared(final IntPredicate order) {
        return (receiver, arguments) -> Ordering.of(receiver, arguments)
                .map(each -> Truth.of(order.test(each)))
                .orElse(Value.undecided());
    }

    private static BiFunction<Object, List<Value>, Value> onReceiver(final Function<Object, Optional<?>> meaning) {
        return (receiver, ignored) -> meaning.apply(receiver).map(Value::of).orElse(Value.undecided());
    }

    private static BiFunction<Object, List<Value>, Value> text(final Function<String, String> change) {
        return onReceiver(receiver -> receiver instanceof String ? Optional.of(change.apply((String) receiver))
                : Optional.empty());
    }

    private static Value equalTo(final Object receiver, final List<Value> arguments) {
        return receiver == null || arguments.size() != 1 ? Value.undecided()
                : Truth.of(Truth.same(receiver, arguments.get(0).held().orElse(null)));
    }

    private static Value got(final Object receiver, final List<Value> arguments) {
        return arguments.isEmpty() ? inner(receiver) : Value.undecided();
    }

    private static Optional<Boolean> present(final Object receiver) {
        return receiver instanceof Optional ? Optional.of(((Optional<?>) receiver).isPresent()) : Optional.empty();
    }

    private static Value inner(final Object receiver) {
        return receiver instanceof Optional ? Value.of(((Optional<?>) receiver).orElse(null)) : Value.undecided();
    }

    private static Optional<?> isEmpty(final Object receiver) {
        if (receiver instanceof Optional) {
            return present(receiver).map(found -> found ? 0 : 1);
        }
        return isEmptyText(receiver);
    }

    private static Optional<?> isEmptyText(final Object receiver) {
        if (receiver instanceof String) {
            return Optional.of(((String) receiver).isEmpty() ? 1 : 0);
        }
        return size(receiver).map(size -> size == 0 ? 1 : 0);
    }

    private static Optional<Integer> size(final Object receiver) {
        if (receiver instanceof Collection) {
            return Optional.of(((Collection<?>) receiver).size());
        }
        return receiver instanceof Map ? Optional.of(((Map<?, ?>) receiver).size()) : Optional.empty();
    }

    private static Value contains(final Object receiver, final List<Value> arguments) {
        final Object sought = arguments.isEmpty() ? null : arguments.get(0).held().orElse(null);
        if (receiver instanceof Collection) {
            return Truth.of(((Collection<?>) receiver).stream().anyMatch(each -> Truth.same(each, sought)));
        }
        return receiver instanceof String && sought instanceof String
                ? Truth.of(((String) receiver).contains((String) sought)) : Value.undecided();
    }
}
