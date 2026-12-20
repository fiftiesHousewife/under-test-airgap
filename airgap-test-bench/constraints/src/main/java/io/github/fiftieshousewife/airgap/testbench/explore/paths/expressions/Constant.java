package io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions;

import java.util.Locale;
import lombok.Value;

/** A constant written in the code: a number, a text, a class, or null. */
@Value
public class Constant implements Expression {

    Object held;

    @Override
    public int size() {
        return 1;
    }

    @Override
    public Expression with(final Substitution actual) {
        return this;
    }

    @Override
    public String toString() {
        return held instanceof String ? String.format(Locale.ROOT, "\"%s\"", held) : String.valueOf(held);
    }
}
