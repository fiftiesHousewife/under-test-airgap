package io.github.fiftieshousewife.airgap.testbench.explore.rules.kinds;

import io.github.fiftieshousewife.airgap.testbench.explore.request.RequestValues;
import io.github.fiftieshousewife.airgap.testbench.words.Numbers;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

// A field's type: a number type takes only a number, text takes any value, and any other type can't be judged from
// the value. Of two, the firmer source's is the stricter, and where it is a number type and the looser text, "x" is a
// value only the looser takes
final class Typed implements Kind {

    private static final List<String> NUMBERS = Arrays.asList("integer", "number");
    private static final String TEXT = "string";

    @Override
    public Verdict verdict(final Held rule, final RequestValues values) {
        return Verdict.of(Sent.valueToCheck(rule, values).flatMap(value -> typed(rule.getValues().get(0), value)));
    }

    private static Optional<Boolean> typed(final String type, final String value) {
        if (NUMBERS.contains(type)) {
            return Optional.of(Numbers.isNumber(value));
        }
        return TEXT.equals(type) ? Optional.of(true) : Optional.empty();
    }

    @Override
    public boolean isLimit() {
        return true;
    }

    @Override
    public <T extends Held> Optional<Order<T>> order(final T one, final T other) {
        final boolean otherFirmer = other.firmness() < one.firmness();
        final T stricter = otherFirmer ? other : one;
        final T looser = otherFirmer ? one : other;
        final boolean breaks = NUMBERS.contains(first(stricter)) && TEXT.equals(first(looser));
        return Optional.of(new Order<>(stricter, looser, breaks ? "x" : null));
    }

    private static String first(final Held rule) {
        return rule.getValues().isEmpty() ? "" : rule.getValues().get(0);
    }
}
