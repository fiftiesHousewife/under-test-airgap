package io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions;

import java.util.Locale;
import lombok.Value;

/** Any member name of a JSON object: what a loop over its keys holds, as a check of unsupported fields reads. */
@Value
public class JsonKey implements Expression {

    Expression object;

    @Override
    public int size() {
        return 1 + object.size();
    }

    @Override
    public Expression with(final Substitution actual) {
        return new JsonKey(object.with(actual));
    }

    @Override
    public String toString() {
        return String.format(Locale.ROOT, "each key of %s", object);
    }
}
