package io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions;

import java.util.Locale;
import lombok.Value;

/** A parameter of the method, by its local variable slot: slot 0 is the object called on, in an instance method. */
@Value
public class Parameter implements Expression {

    int slot;

    @Override
    public int size() {
        return 1;
    }

    @Override
    public boolean readsParameters() {
        return true;
    }

    @Override
    public Expression substituted(final Substitution actual) {
        return actual.of(this);
    }

    @Override
    public String toString() {
        return String.format(Locale.ROOT, "p%d", slot);
    }
}
