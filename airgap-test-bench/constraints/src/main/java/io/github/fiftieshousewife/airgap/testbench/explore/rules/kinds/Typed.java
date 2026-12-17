package io.github.fiftieshousewife.airgap.testbench.explore.rules.kinds;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

// A field's type: a number type takes only a number, text takes any value, and any other type can't be judged from
// the value. Of two, the firmer source's is the stricter, and where it is a number type and the looser text, "x" is a
// value only the looser takes
final class Typed implements Kind {

    private static final List<String> NUMBERS = Arrays.asList("integer", "number");
    private static final String TEXT = "string";
    private static final Pattern NUMBER = Pattern.compile("-?\\d{1,18}(\\.\\d{1,18})?");

    @Override
    public Optional<Boolean> judged(final Held rule, final Map<String, String> body) {
        final String value = body.get(rule.getPath());
        if (value == null || rule.getValues().isEmpty()) {
            return Optional.empty();
        }
        final String type = rule.getValues().get(0);
        if (NUMBERS.contains(type)) {
            return Optional.of(NUMBER.matcher(value).matches());
        }
        return TEXT.equals(type) ? Optional.of(true) : Optional.empty();
    }

    @Override
    public boolean isLimit() {
        return true;
    }

    @Override
    public <T extends Held> Optional<Order<T>> ordered(final T one, final T other) {
        final boolean otherFirmer = other.rank() < one.rank();
        final T stricter = otherFirmer ? other : one;
        final T looser = otherFirmer ? one : other;
        final boolean breaks = NUMBERS.contains(first(stricter)) && TEXT.equals(first(looser));
        return Optional.of(new Order<>(stricter, looser, breaks ? "x" : null));
    }

    private static String first(final Held rule) {
        return rule.getValues().isEmpty() ? "" : rule.getValues().get(0);
    }
}
