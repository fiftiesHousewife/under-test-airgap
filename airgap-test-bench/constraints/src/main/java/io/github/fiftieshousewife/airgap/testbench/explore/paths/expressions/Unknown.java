package io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions;

import java.util.Locale;
import lombok.Value;

/** A value the analysis can't follow, with why: an instruction it doesn't read, a loop, or a bound reached. */
@Value
public class Unknown implements Expression {

    String why;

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
        return String.format(Locale.ROOT, "?%s", why);
    }
}
